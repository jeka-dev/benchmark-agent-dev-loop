package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
import org.example.library.book.Book;
import org.example.library.book.BookRepository;
import org.example.library.loan.LoanRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Different people borrow the same book at the same moment, through a real HTTP server.
 * A race doesn't show up every time, hence the many rounds.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:borrow-concurrency")
class BorrowConcurrencyTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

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
            long bookId = books.save(new Book("Book " + round, "Someone")).getId();

            List<Integer> statuses = statusesOf(atTheSameMoment(borrowRequests(bookId, round)));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsReturned() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
        HttpResponse<String> currentLoan = borrow(bookId, "First");

        for (int round = 1; round <= ROUNDS; round++) {
            int loanId = JsonPath.read(currentLoan.body(), "$.id");
            List<Callable<HttpResponse<String>>> requests = borrowRequests(bookId, round);
            requests.add(() -> post("/loans/" + loanId + "/return", ""));

            List<HttpResponse<String>> responses = atTheSameMoment(requests);

            assertThat(responses.removeLast().statusCode()).as("return in round %d", round).isEqualTo(200);
            assertThat(statusesOf(responses)).as("round %d", round).isSubsetOf(201, 409);
            List<HttpResponse<String>> created = responses.stream().filter(r -> r.statusCode() == 201).toList();
            assertThat(created).as("round %d", round).hasSizeLessThanOrEqualTo(1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(created.isEmpty());
            assertThat(loans.findAll()).filteredOn(loan -> !loan.isReturned()).hasSize(created.size());

            currentLoan = created.isEmpty() ? borrow(bookId, "Next " + round) : created.getFirst();
            assertThat(currentLoan.statusCode()).isEqualTo(201);
        }
    }

    private List<Callable<HttpResponse<String>>> borrowRequests(long bookId, int round) {
        List<Callable<HttpResponse<String>>> requests = new ArrayList<>();
        for (int i = 1; i <= BORROWERS; i++) {
            String borrower = "Borrower " + round + "-" + i; // distinct, so that the loan limit plays no role
            requests.add(() -> borrow(bookId, borrower));
        }
        return requests;
    }

    private List<HttpResponse<String>> atTheSameMoment(List<Callable<HttpResponse<String>>> requests)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<HttpResponse<String>>> futures = new ArrayList<>();
        for (Callable<HttpResponse<String>> request : requests) {
            futures.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<HttpResponse<String>> responses = new ArrayList<>();
        for (Future<HttpResponse<String>> future : futures) {
            responses.add(future.get());
        }
        return responses;
    }

    private static List<Integer> statusesOf(List<HttpResponse<String>> responses) {
        return responses.stream().map(HttpResponse::statusCode).toList();
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws Exception {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
