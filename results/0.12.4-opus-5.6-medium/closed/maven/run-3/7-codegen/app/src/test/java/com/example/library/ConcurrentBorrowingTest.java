package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

/** Sends truly simultaneous HTTP requests, over many rounds as a race does not show every time. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 16;

    @Value("${local.server.port}")
    int port;
    @Autowired
    BookRepository books;
    @Autowired
    LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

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
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();

            List<Integer> statuses = simultaneously(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
        }
    }

    @Test
    void bookReturnedWhileOthersBorrowItIsLentAtMostOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Book book = books.save(new Book("Book " + round, "Author"));
            Loan loan = loans.save(new Loan(book, "First " + round));
            books.save(book);

            List<Callable<Integer>> requests = borrowRequests(book.getId(), round);
            requests.add(() -> post("/loans/" + loan.getId() + "/return", ""));
            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.removeLast()).as("return, round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            int lent = Collections.frequency(statuses, 201);
            assertThat(lent).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(books.findById(book.getId()).orElseThrow().isAvailable())
                    .as("available after round %d", round).isEqualTo(lent == 0);
        }
    }

    /** One request per borrower, all different so that the limit of loans per borrower is not involved. */
    private List<Callable<Integer>> borrowRequests(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower %d-%d\"}".formatted(round, i);
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    /** Runs the requests from as many threads, released together, and returns their results in order. */
    private List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            futures.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        return statuses;
    }

    private int post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, BodyHandlers.discarding()).statusCode();
    }
}
