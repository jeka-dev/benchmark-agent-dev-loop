package app;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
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

/** Sends simultaneous requests over real HTTP, in many rounds as a race doesn't show up each time. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowingIT {

    private static final int ROUNDS = 100;

    private static final int CLIENTS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();

    private final ExecutorService clients = Executors.newFixedThreadPool(CLIENTS);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        clients.shutdownNow();
        http.close();
    }

    @Test
    void sameBook_differentBorrowers_exactlyOneGetsIt() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook(round);
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                String borrower = "Borrower " + round + "-" + i;
                requests.add(() -> borrow(bookId, borrower).statusCode());
            }

            List<Integer> statuses = sendTogether(requests);

            String message = "round " + round + ": " + statuses;
            assertEquals(1, Collections.frequency(statuses, 201), message);
            assertEquals(CLIENTS - 1, Collections.frequency(statuses, 409), message);
            assertEquals(1, activeLoans(bookId), message);
        }
    }

    @Test
    void sameBook_borrowedWhileReturned_isNeverLentTwice() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook(round);
            Number loanId = JsonPath.read(borrow(bookId, "First " + round).body(), "$.id");
            int returns = CLIENTS / 4;
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                String borrower = "Borrower " + round + "-" + i;
                requests.add(i < returns
                        ? () -> post("/loans/" + loanId + "/return", "").statusCode()
                        : () -> borrow(bookId, borrower).statusCode());
            }

            List<Integer> statuses = sendTogether(requests);

            String message = "round " + round + ": " + statuses;
            List<Integer> returnStatuses = statuses.subList(0, returns);
            List<Integer> borrowStatuses = statuses.subList(returns, CLIENTS);
            // Nobody gets the book if all the borrowings came before the return
            int borrowed = Collections.frequency(borrowStatuses, 201);
            assertTrue(borrowed <= 1, message);
            assertEquals(borrowStatuses.size() - borrowed, Collections.frequency(borrowStatuses, 409), message);
            assertEquals(1, Collections.frequency(returnStatuses, 200), message);
            assertEquals(returns - 1, Collections.frequency(returnStatuses, 409), message);
            assertEquals(borrowed, activeLoans(bookId), message);
            assertEquals(borrowed == 0, books.findById(bookId).orElseThrow().isAvailable(), message);
        }
    }

    /** Sends the requests at the same moment, and returns their statuses in the same order. */
    private List<Integer> sendTogether(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            responses.add(clients.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
    }

    private long createBook(int round) {
        return books.save(new Book("Book " + round, "Author")).getId();
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws IOException, InterruptedException {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
