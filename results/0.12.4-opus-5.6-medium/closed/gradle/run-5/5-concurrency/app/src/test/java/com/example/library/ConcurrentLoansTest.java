package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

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

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Races simultaneous requests over real HTTP, for many rounds since a race does not show up every time. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentLoansTest {

    private static final int ROUNDS = 100;
    private static final int CLIENTS = 16;

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(CLIENTS + 1);
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;
    @Autowired
    BookRepository books;
    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterAll
    static void shutDown() {
        EXECUTOR.shutdown();
        HTTP.close();
    }

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = simultaneously(borrowers(round, bookId));

            assertOneWinner(statuses, round);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Book book = books.save(new Book("Dune", "Frank Herbert"));
            assertThat(borrow(book.getId(), "previous-" + round)).isEqualTo(201);
            long loanId = loans.findAll().stream().mapToLong(Loan::getId).max().orElseThrow();
            List<Callable<Integer>> requests = borrowers(round, book.getId());
            requests.add(() -> send("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).allMatch(s -> s == 201 || s == 409);
            long winners = Collections.frequency(statuses, 201);
            assertThat(winners).as("winners in round %d", round).isLessThanOrEqualTo(1);
            assertThat(books.findById(book.getId()).orElseThrow().isAvailable()).isEqualTo(winners == 0);
        }
    }

    private static void assertOneWinner(List<Integer> statuses, int round) {
        assertThat(statuses).as("round %d", round).allMatch(s -> s == 201 || s == 409);
        assertThat(Collections.frequency(statuses, 201)).as("winners in round %d", round).isEqualTo(1);
    }

    /** One request per client, each with its own name so that the limit of loans per borrower plays no part. */
    private List<Callable<Integer>> borrowers(int round, long bookId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int client = 0; client < CLIENTS; client++) {
            String borrower = "borrower-" + round + "-" + client;
            requests.add(() -> borrow(bookId, borrower));
        }
        return requests;
    }

    private static List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            results.add(EXECUTOR.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private int borrow(long bookId, String borrower) throws Exception {
        return send("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private int send(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
