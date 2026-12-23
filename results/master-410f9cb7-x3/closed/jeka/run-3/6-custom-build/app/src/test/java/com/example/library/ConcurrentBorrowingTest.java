package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Sends simultaneous requests to the real HTTP server. A race doesn't show up each time, hence the many rounds.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // Not the database of the other tests, which run in the same JVM
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;
    private static final int CLIENTS = 24;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(CLIENTS);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOneOfDifferentBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = newBook();
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                String borrower = "borrower-" + round + "-" + i;
                requests.add(() -> borrow(bookId, borrower).statusCode());
            }

            assertEquals(oneCreatedOthersConflict(), sendTogether(requests), "round " + round);
            assertEquals(round + 1, loans.count());
        }
    }

    @Test
    void exactlyOneRequestOfTheSameBorrowerGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = newBook();
            String borrower = "borrower-" + round;

            assertEquals(oneCreatedOthersConflict(),
                    sendTogether(Collections.nCopies(CLIENTS, () -> borrow(bookId, borrower).statusCode())),
                    "round " + round);
            assertEquals(round + 1, loans.count());
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = newBook();
            Number loanId = JsonPath.read(borrow(bookId, "first-" + round).body(), "$.id");
            List<Callable<Integer>> requests = new ArrayList<>();
            requests.add(() -> post("/loans/" + loanId + "/return", "").statusCode());
            for (int i = 1; i < CLIENTS; i++) {
                String borrower = "borrower-" + round + "-" + i;
                requests.add(() -> borrow(bookId, borrower).statusCode());
            }

            List<Integer> statuses = sendTogether(requests);
            long created = Collections.frequency(statuses, 201);
            assertEquals(1, Collections.frequency(statuses, 200), () -> "return failed: " + statuses);
            assertTrue(created <= 1, () -> "several loans: " + statuses);
            assertEquals(CLIENTS - 1 - created, Collections.frequency(statuses, 409), () -> "not 409: " + statuses);
            // The book is on loan only if someone got it
            assertEquals(created == 0, books.findById(bookId).orElseThrow().isAvailable());
        }
    }

    private static List<Integer> oneCreatedOthersConflict() {
        List<Integer> statuses = new ArrayList<>(Collections.nCopies(CLIENTS, 409));
        statuses.set(0, 201);
        return statuses;
    }

    /** Returns the sorted statuses of the requests, all sent at the same moment. */
    private List<Integer> sendTogether(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            responses.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        Collections.sort(statuses);
        return statuses;
    }

    private long newBook() {
        return books.save(new Book("Dune", "Frank Herbert")).getId();
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws Exception {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
