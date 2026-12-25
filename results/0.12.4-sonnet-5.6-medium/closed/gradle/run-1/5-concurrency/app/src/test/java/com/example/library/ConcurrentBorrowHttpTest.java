package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at once, over real HTTP against the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 32;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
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

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        try (var pool = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Herbert")).getId();
                var barrier = new CyclicBarrier(BORROWERS);
                var requests = new ArrayList<Future<Integer>>();
                for (int i = 0; i < BORROWERS; i++) {
                    // A different name each time, so the limit per borrower never causes a 409.
                    String borrower = "reader-" + round + "-" + i;
                    requests.add(pool.submit(() -> {
                        barrier.await(10, TimeUnit.SECONDS);
                        return borrow(bookId, borrower);
                    }));
                }

                var expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
                expected.add(201);
                assertThat(statuses(requests)).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).isEqualTo(round + 1);
            }
        }
    }

    private int borrow(long bookId, String borrower) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + borrower + "\"}"))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static List<Integer> statuses(List<Future<Integer>> requests)
            throws InterruptedException, ExecutionException {
        var statuses = new ArrayList<Integer>();
        for (var request : requests) {
            statuses.add(request.get());
        }
        return statuses;
    }
}
