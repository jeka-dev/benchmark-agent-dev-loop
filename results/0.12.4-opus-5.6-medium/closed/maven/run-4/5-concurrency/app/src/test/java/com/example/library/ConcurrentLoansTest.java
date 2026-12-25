package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Races requests over real HTTP. A race may go right by luck, hence the many rounds. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans;DB_CLOSE_DELAY=-1")
class ConcurrentLoansTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    private static ExecutorService executor;
    private static HttpClient client;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeAll
    static void start() {
        executor = Executors.newFixedThreadPool(BORROWERS + 1);
        client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    @AfterAll
    static void stop() {
        client.close();
        executor.close();
    }

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();

            List<Integer> statuses = simultaneously(borrowers(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            assertThat(isAvailable(bookId)).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            HttpResponse<String> loan = borrow(bookId, "first " + round);
            Number loanId = JsonPath.read(loan.body(), "$.id");
            List<Callable<Integer>> requests = borrowers(bookId, round);
            requests.add(() -> post("/loans/" + loanId + "/return", "").statusCode());

            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(isAvailable(bookId)).as("round %d", round).isEqualTo(borrowed == 0);
        }
    }

    private long createBook() {
        return books.save(new Book("Dune", "Frank Herbert")).getId();
    }

    private boolean isAvailable(long bookId) {
        return books.findById(bookId).orElseThrow().isAvailable();
    }

    /** Different people, so that the limit of loans per borrower plays no part. */
    private List<Callable<Integer>> borrowers(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String borrower = "borrower " + round + "-" + i;
            requests.add(() -> borrow(bookId, borrower).statusCode());
        }
        return requests;
    }

    private List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(requests.size());
        List<Callable<Integer>> aligned = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            aligned.add(() -> {
                barrier.await();
                return request.call();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : executor.invokeAll(aligned)) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws Exception {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
