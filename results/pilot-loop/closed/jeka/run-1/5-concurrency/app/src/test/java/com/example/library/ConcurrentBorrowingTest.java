package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Several people borrow the same book at the very same moment, over real HTTP. A race does not show up every time,
 * hence the many rounds.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;

    private static final int BORROWERS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long bookId = books.save(new Book("Book " + round, "Some Author")).getId();

                List<Future<Integer>> responses = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    HttpRequest request = borrowRequest(bookId, "Borrower " + round + "-" + i);
                    responses.add(executor.submit(() -> {
                        start.await();
                        return client.send(request, BodyHandlers.discarding()).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : responses) {
                    statuses.add(response.get());
                }

                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
                assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
            }
        }
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
    }

}
