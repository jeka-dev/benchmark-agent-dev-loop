package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Several people borrow the same book at the very same moment, through the real HTTP server. A race does not show up
 * every time, hence the many rounds.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.shutdownNow();
        client.close();
    }

    @Test
    void exactlyOneBorrowerGetsAnAvailableBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();

            List<Integer> statuses = atTheSameTime(borrowers(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(currentLoans(bookId)).as("round %d", round).isEqualTo(1);
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();
            HttpResponse<String> firstLoan = borrow(bookId, "First of round " + round);
            long loanId = JsonPath.<Number>read(firstLoan.body(), "$.id").longValue();
            List<Callable<Integer>> requests = borrowers(bookId, round);
            requests.add(() -> post("/loans/" + loanId + "/return", "").statusCode());

            List<Integer> statuses = atTheSameTime(requests);

            assertThat(statuses.removeLast()).as("return, round %d", round).isEqualTo(200);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(borrowed).as("round %d: %s", round, statuses).isLessThanOrEqualTo(1);
            assertThat(Collections.frequency(statuses, 409)).as("round %d: %s", round, statuses)
                    .isEqualTo(BORROWERS - borrowed);
            assertThat(currentLoans(bookId)).as("round %d", round).isEqualTo(borrowed);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).as("round %d", round)
                    .isEqualTo(borrowed == 0);
        }
    }

    /** One request per borrower, all with different names so that only the state of the book matters. */
    private List<Callable<Integer>> borrowers(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String borrower = "Borrower " + round + "-" + i;
            requests.add(() -> borrow(bookId, borrower).statusCode());
        }
        return requests;
    }

    /** Runs the requests simultaneously and returns their statuses, in the same order. */
    private List<Integer> atTheSameTime(List<Callable<Integer>> requests) throws Exception {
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

    private HttpResponse<String> borrow(long bookId, String borrower) throws Exception {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(json))
                .build();
        return client.send(request, BodyHandlers.ofString());
    }

    private long currentLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }
}
