package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.support.TransactionTemplate;

/** Many people borrow the same book at the very same moment, over real HTTP connections. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private TransactionTemplate transaction;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @ParameterizedTest(name = "{0} rounds of {1} borrowers")
    @CsvSource({"200, 2", "100, 16", "10, 150"})
    void exactlyOneBorrowerGetsTheBook(int rounds, int borrowers) throws Exception {
        List<Map<Integer, Integer>> outcomes = new ArrayList<>();
        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(borrowers)) {
            for (int round = 0; round < rounds; round++) {
                long bookId = books.save(new Book("Book " + round, "Author")).getId();
                outcomes.add(borrowAllAtOnce(client, executor, bookId, round, borrowers));
            }
        }

        // status -> number of responses, for each round
        Map<Integer, Integer> expected = Map.of(201, 1, 409, borrowers - 1);
        assertThat(outcomes).isEqualTo(Collections.nCopies(rounds, expected));
        assertThat(loans.count()).isEqualTo(rounds);
    }

    /** The database gives up waiting for a locked row after 2 seconds: that must not surface as a 500. */
    @Test
    void borrowerWaitingTooLongForAnotherOneGetsAConflict() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

        try (HttpClient client = HttpClient.newHttpClient()) {
            Integer status = transaction.execute(tx -> {
                books.findByIdForUpdate(bookId).orElseThrow().setAvailable(false);
                // This transaction keeps the book locked until the other borrower has its response.
                return client.sendAsync(borrowRequest(bookId, "Bob"), BodyHandlers.discarding()).join().statusCode();
            });

            assertThat(status).isEqualTo(409);
        }
        assertThat(loans.count()).isZero();
    }

    private Map<Integer, Integer> borrowAllAtOnce(HttpClient client, ExecutorService executor, long bookId,
            int round, int borrowers) throws Exception {
        CyclicBarrier start = new CyclicBarrier(borrowers);
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < borrowers; i++) {
            HttpRequest request = borrowRequest(bookId, "Borrower " + round + "-" + i);
            attempts.add(() -> {
                start.await();
                return client.send(request, BodyHandlers.discarding()).statusCode();
            });
        }
        Map<Integer, Integer> responsesByStatus = new TreeMap<>();
        for (Future<Integer> status : executor.invokeAll(attempts)) {
            responsesByStatus.merge(status.get(), 1, Integer::sum);
        }
        return responsesByStatus;
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(20))
                .POST(BodyPublishers.ofString("{\"borrower\": \"%s\"}".formatted(borrower)))
                .build();
    }
}
