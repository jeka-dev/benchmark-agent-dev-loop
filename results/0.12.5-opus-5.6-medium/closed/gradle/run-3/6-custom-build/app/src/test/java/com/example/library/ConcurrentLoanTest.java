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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Sends simultaneous requests to the real server, over many rounds because races only show up sometimes. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        // Not the database of the other tests, whose context stays open.
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans;DB_CLOSE_DELAY=-1")
class ConcurrentLoanTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 16;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(PEOPLE + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void stop() {
        executor.close();
        client.close();
    }

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = simultaneously(borrowers(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(activeLoans(bookId)).isEqualTo(1);
            assertThat(isAvailable(bookId)).isFalse();
        }
    }

    @Test
    void atMostOnePersonGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
            Number loanId = JsonPath.read(borrow(bookId, "First " + round).body(), "$.id");
            List<Callable<Integer>> requests = borrowers(bookId, round);
            requests.add(() -> post("/loans/" + loanId + "/return", "").statusCode());

            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.removeLast()).as("return, round %d", round).isEqualTo(200);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(statuses).as("round %d", round).allMatch(status -> status == 201 || status == 409);
            assertThat(borrowed).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).isEqualTo(borrowed);
            assertThat(isAvailable(bookId)).isEqualTo(borrowed == 0);
        }
    }

    private List<Callable<Integer>> borrowers(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) {
            // Everyone is different, so that the limit of loans per borrower plays no part.
            String borrower = "Person " + round + "-" + i;
            requests.add(() -> borrow(bookId, borrower).statusCode());
        }
        return requests;
    }

    private List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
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

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return client.send(request, BodyHandlers.ofString());
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }

    private boolean isAvailable(long bookId) {
        return books.findById(bookId).orElseThrow().isAvailable();
    }
}
