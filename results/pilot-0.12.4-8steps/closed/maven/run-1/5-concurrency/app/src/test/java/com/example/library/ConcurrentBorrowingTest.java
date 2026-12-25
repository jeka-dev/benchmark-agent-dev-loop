package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Many people going for the same book at the very same moment, over real HTTP. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newCachedThreadPool();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = allAtOnce(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            assertThat(isAvailable(bookId)).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
            long loanId = loanService.borrowBook(bookId, "Previous borrower").id();
            List<Callable<Integer>> requests = borrowRequests(bookId, round);
            requests.addFirst(() -> post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = allAtOnce(requests);

            assertThat(statuses.removeFirst()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(borrowed).as("borrowers in round %d", round).isLessThanOrEqualTo(1);
            assertThat(isAvailable(bookId)).isEqualTo(borrowed == 0);
        }
    }

    private List<Callable<Integer>> borrowRequests(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // Different people, so that the limit of loans per borrower plays no part
            String body = "{\"borrower\": \"Borrower %d-%d\"}".formatted(round, i);
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    /** Sends all the requests together, and returns their statuses in the same order. */
    private List<Integer> allAtOnce(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            results.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private int post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, BodyHandlers.discarding()).statusCode();
    }

    private boolean isAvailable(long bookId) {
        return books.findById(bookId).orElseThrow().isAvailable();
    }
}
