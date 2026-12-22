package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Races real HTTP requests; many rounds, as a race condition does not show every time. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 20;
    private static final int BORROWERS = 20;

    @LocalServerPort
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.close();
        http.close();
    }

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.createBook("Dune", "Frank Herbert").id();

            List<Integer> statuses = allAtOnce(borrowers(round, bookId));

            assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            assertThat(library.getBook(bookId).available()).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.createBook("Dune", "Frank Herbert").id();
            long loanId = library.borrowBook(bookId, "first-" + round).id();
            long loansBefore = loans.count();
            List<Callable<Integer>> requests = borrowers(round, bookId);
            requests.add(() -> post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = allAtOnce(requests);

            assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            long borrowed = statuses.stream().filter(status -> status == 201).count();
            assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(loans.count()).isEqualTo(loansBefore + borrowed);
            assertThat(library.getBook(bookId).available()).isEqualTo(borrowed == 0);
        }
    }

    private List<Callable<Integer>> borrowers(int round, long bookId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"borrower-%d-%d\"}".formatted(round, i);
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    /** Runs the requests together, each thread waiting for the others before sending. */
    private List<Integer> allAtOnce(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            results.add(executor.submit(() -> {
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

    private int post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return http.send(request, BodyHandlers.discarding()).statusCode();
    }
}
