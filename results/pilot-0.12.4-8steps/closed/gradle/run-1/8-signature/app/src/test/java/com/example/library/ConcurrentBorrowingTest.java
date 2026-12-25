package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends simultaneous requests to the real HTTP server, many times over since a race only shows up sometimes. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        // Not shared with the other tests, which use another application context.
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 20;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> oneCreatedAndTheOthersInConflict = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        oneCreatedAndTheOthersInConflict.set(0, 201);

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Book " + round, "Someone")).getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    HttpRequest request = borrowRequest(bookId, "Borrower %d of round %d".formatted(i, round));
                    requests.add(() -> {
                        start.await();
                        return client.send(request, BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : executor.invokeAll(requests)) {
                    statuses.add(response.get());
                }

                assertThat(statuses)
                        .as("statuses of round %d", round)
                        .containsExactlyInAnyOrderElementsOf(oneCreatedAndTheOthersInConflict);
            }
        }

        assertThat(loans.findAll()).hasSize(ROUNDS).noneMatch(Loan::isReturned);
        assertThat(books.findAll()).hasSize(ROUNDS).noneMatch(Book::isAvailable);
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:%d/books/%d/loans".formatted(port, bookId)))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"borrower\": \"%s\"}".formatted(borrower)))
                .build();
    }
}
