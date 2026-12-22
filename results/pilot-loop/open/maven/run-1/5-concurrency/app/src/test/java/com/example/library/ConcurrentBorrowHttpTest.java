package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.BookRequest;
import com.example.library.book.BookService;
import com.example.library.loan.LoanRepository;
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
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.core.env.Environment;

/** Sends simultaneous requests to the real server, so that request threads and commits interleave as in production. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    @Autowired
    private Environment environment;

    @Autowired
    private BookService bookService;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneOfSeveralSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> oneCreatedOthersConflict = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        oneCreatedOthersConflict.set(0, 201);

        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                Long bookId = bookService.create(new BookRequest("Dune", "Frank Herbert")).id();
                long loansBefore = loans.count();

                List<Integer> statuses = borrowSimultaneously(client, executor, bookId, round);

                assertThat(statuses).as("statuses in round %d", round)
                        .containsExactlyInAnyOrderElementsOf(oneCreatedOthersConflict);
                assertThat(loans.count() - loansBefore).as("loans created in round %d", round).isEqualTo(1);
            }
        }
    }

    private List<Integer> borrowSimultaneously(HttpClient client, ExecutorService executor, Long bookId, int round)
            throws Exception {
        URI uri = URI.create("http://localhost:%s/books/%d/loans"
                .formatted(environment.getRequiredProperty("local.server.port"), bookId));
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Future<Integer>> responses = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // A new name each time, so that the limit of books per borrower never causes the 409
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .header("Content-Type", "application/json")
                    .POST(BodyPublishers.ofString("{\"borrower\": \"Borrower %d-%d\"}".formatted(round, i)))
                    .build();
            responses.add(executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return client.send(request, BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get(30, TimeUnit.SECONDS));
        }
        return statuses;
    }
}
