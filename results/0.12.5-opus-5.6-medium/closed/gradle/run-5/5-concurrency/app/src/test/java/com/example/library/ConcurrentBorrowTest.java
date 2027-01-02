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
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.core.env.Environment;

/** Races borrowers for the same book through the real HTTP server, over many rounds. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int BORROWERS = 20;
    private static final int ROUNDS = 50;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LibraryService library;

    @Autowired
    private Environment environment;

    @Test
    void exactlyOneOfTheSimultaneousBorrowersGetsTheBook() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                List<Integer> statuses = race(client, executor, bookId);

                assertThat(statuses).as("statuses in round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                List<Loan> active = loans.findAll().stream().filter(loan -> !loan.isReturned()).toList();
                assertThat(active).as("active loans in round %d", round).hasSize(1);
                library.returnLoan(active.getFirst().getId());
            }
        }
    }

    private List<Integer> race(HttpClient client, ExecutorService executor, long bookId) throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port")
                + "/books/" + bookId + "/loans");
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // Distinct borrowers, so that the limit of loans per borrower cannot hide the bug
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"Borrower " + i + "\"}"))
                    .build();
            results.add(executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get(30, TimeUnit.SECONDS));
        }
        return statuses;
    }
}
