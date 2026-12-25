package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Races requests against a real server, over many rounds because a race may not show up in a single one. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTests {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService pool = Executors.newFixedThreadPool(BORROWERS + 1);

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        pool.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOneOfTheSimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = race(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409);
            assertThat(Collections.frequency(statuses, 201)).as("round %d: %s", round, statuses).isEqualTo(1);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Book book = new Book("Dune", "Frank Herbert");
            Loan loan = new Loan(book, "previous borrower");
            long bookId = books.save(book).getId();
            long loanId = loans.save(loan).getId();
            List<HttpRequest> requests = borrowRequests(bookId, round);
            requests.add(postJson("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = race(requests);

            assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(borrowed).as("round %d: %s", round, statuses).isLessThanOrEqualTo(1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(borrowed == 0);
        }
    }

    /** Different borrowers, so that the limit of loans per borrower plays no part. */
    private List<HttpRequest> borrowRequests(long bookId, int round) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            requests.add(postJson("/books/" + bookId + "/loans", "{\"borrower\": \"b" + round + "-" + i + "\"}"));
        }
        return requests;
    }

    private HttpRequest postJson(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /** Sends all the requests at the same moment; the statuses are in the order of the requests. */
    private List<Integer> race(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (HttpRequest request : requests) {
            responses.add(pool.submit(() -> {
                start.await();
                return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
    }
}
