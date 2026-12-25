package org.example.library;

import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.example.library.loan.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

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

/** Several people borrow the same book at the same moment, through a real HTTP server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    private static final int BORROWERS = 16;
    private static final int ROUNDS = 50;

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
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        try (HttpClient client = HttpClient.newHttpClient();
             ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Book " + round, "Someone")).getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> attempts = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    // Distinct names, so that the limit of loans per borrower plays no role
                    HttpRequest request = borrowRequest(bookId, "Borrower " + round + "-" + i);
                    attempts.add(() -> {
                        start.await();
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> attempt : executor.invokeAll(attempts)) {
                    statuses.add(attempt.get());
                }
                Collections.sort(statuses);

                assertEquals(expected, statuses, "statuses of round " + round);
                assertEquals(round + 1, loans.count(), "one loan per book");
            }
        }
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
    }
}
