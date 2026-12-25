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
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Races real HTTP requests for the same book, on a database separate from the other tests'. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "spring.datasource.url=jdbc:h2:mem:race")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 10;
    private static final int BORROWERS = 32;

    @LocalServerPort
    private int port;
    @Autowired
    private BookRepository books;
    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.addFirst(201);
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                assertThat(race(client, executor, bookId)).as("statuses of round %d", round).isEqualTo(expected);

                List<Loan> active = loans.findAll().stream().filter(loan -> !loan.isReturned()).toList();
                assertThat(active).as("active loans of round %d", round).hasSize(1);
                assertThat(post(client, "/loans/" + active.getFirst().getId() + "/return", "")).isEqualTo(200);
            }
        }
    }

    /** Has every borrower, each with a different name, ask for the book at once; returns the sorted statuses. */
    private List<Integer> race(HttpClient client, ExecutorService executor, long bookId) throws Exception {
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Future<Integer>> responses = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower " + i + "\"}";
            responses.add(executor.submit(() -> {
                start.await();
                return post(client, "/books/" + bookId + "/loans", body);
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        Collections.sort(statuses);
        return statuses;
    }

    private int post(HttpClient client, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return client.send(request, BodyHandlers.discarding()).statusCode();
    }
}
