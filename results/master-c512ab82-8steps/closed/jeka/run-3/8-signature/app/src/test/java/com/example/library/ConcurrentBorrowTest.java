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
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrow the same book at the very same moment, through the real HTTP server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int BORROWERS = 30;

    // A race doesn't show up each time
    private static final int ROUNDS = 40;

    @LocalServerPort
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long bookId = library.addBook("Book " + round, "Someone").getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // A new borrower each time, so that the limit of loans can't be what refuses the request
                    String borrower = "Borrower " + round + "-" + i;
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return borrow(client, bookId, borrower);
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : executor.invokeAll(requests)) {
                    statuses.add(response.get());
                }

                assertThat(statuses).as("statuses of round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            }
        }
    }

    private int borrow(HttpClient client, long bookId, String borrower) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
        return client.send(request, BodyHandlers.discarding()).statusCode();
    }
}
