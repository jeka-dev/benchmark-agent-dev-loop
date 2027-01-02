package org.example.library;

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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Different people borrow the same book at the same moment, through the real HTTP server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowingTest {

    private static final int PEOPLE = 16;
    private static final int ROUNDS = 100; // a race does not show up each time

    @Value("${local.server.port}")
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE - 1, 409));
        expected.addFirst(201);

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                long loansBefore = loans.count();

                List<Integer> statuses = borrowTogether(client, executor, bookId, round);

                assertThat(statuses).as("statuses of round %d", round).isEqualTo(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(loansBefore + 1);
                assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
            }
        }
    }

    /** Returns the sorted statuses. */
    private List<Integer> borrowTogether(HttpClient client, ExecutorService executor, long bookId, int round)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(PEOPLE);
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) {
            // A new name each time, so that nobody reaches the limit of loans per borrower
            HttpRequest request = HttpRequest
                    .newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"Person %d-%d\"}".formatted(round, i)))
                    .build();
            borrowings.add(() -> {
                start.await();
                return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : executor.invokeAll(borrowings)) {
            statuses.add(future.get());
        }
        Collections.sort(statuses);
        return statuses;
    }
}
