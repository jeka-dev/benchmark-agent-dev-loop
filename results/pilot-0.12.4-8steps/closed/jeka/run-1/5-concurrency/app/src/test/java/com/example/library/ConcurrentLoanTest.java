package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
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
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Borrows the same book at the same moment through the real HTTP server. A race doesn't show up each time, so the
 * scenario is repeated.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans;DB_CLOSE_DELAY=-1")
class ConcurrentLoanTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 16;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Test
    void exactlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.addFirst(201);

        try (HttpClient client = HttpClient.newHttpClient();
             ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                Long bookId = books.save(new Book("Book " + round, "Anyone")).getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Future<Integer>> responses = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    HttpRequest request = borrowRequest(bookId, "Borrower " + round + "-" + i);
                    responses.add(executor.submit(() -> {
                        start.await();
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : responses) {
                    statuses.add(response.get());
                }

                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            }
        }
    }

    private HttpRequest borrowRequest(Long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
    }
}
