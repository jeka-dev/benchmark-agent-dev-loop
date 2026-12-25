package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends truly simultaneous requests to a running server. Repeated, since a race does not show up every time. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrencyTest {

    private static final int REQUESTS = 20;
    private static final int ROUNDS = 50;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);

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

    @RepeatedTest(ROUNDS)
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

        List<Integer> statuses = sendTogether(borrowRequests(bookId, REQUESTS));

        assertOneSucceeded(statuses, 201);
        assertThat(loans.count()).isEqualTo(1);
        assertThat(isAvailable(bookId)).isFalse();
    }

    @RepeatedTest(ROUNDS)
    void onlyOneOfSimultaneousReturnsSucceeds() throws Exception {
        Loan loan = givenLoan();

        List<Integer> statuses = sendTogether(Collections.nCopies(REQUESTS, returnRequest(loan.getId())));

        assertOneSucceeded(statuses, 200);
        assertThat(isAvailable(loan.getBook().getId())).isTrue();
    }

    @RepeatedTest(ROUNDS)
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        Loan loan = givenLoan();
        long bookId = loan.getBook().getId();
        List<HttpRequest> requests = new ArrayList<>(borrowRequests(bookId, REQUESTS - 1));
        requests.addFirst(returnRequest(loan.getId()));

        List<Integer> statuses = sendTogether(requests);

        assertThat(statuses.getFirst()).isEqualTo(200);
        List<Integer> borrows = statuses.subList(1, statuses.size());
        long successes = Collections.frequency(borrows, 201);
        assertThat(borrows).containsAnyOf(409).isSubsetOf(201, 409);
        assertThat(successes).isLessThanOrEqualTo(1);
        assertThat(isAvailable(bookId)).isEqualTo(successes == 0);
    }

    private static void assertOneSucceeded(List<Integer> statuses, int success) {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(REQUESTS - 1, 409));
        expected.add(success);
        assertThat(statuses).containsExactlyInAnyOrderElementsOf(expected);
    }

    private Loan givenLoan() {
        Book book = new Book("Dune", "Frank Herbert");
        book.setAvailable(false);
        return loans.save(new Loan(books.save(book), "First borrower"));
    }

    private boolean isAvailable(long bookId) {
        return books.findById(bookId).orElseThrow().isAvailable();
    }

    private List<HttpRequest> borrowRequests(long bookId, int count) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            requests.add(post("/books/" + bookId + "/loans", "{\"borrower\": \"Borrower " + i + "\"}"));
        }
        return requests;
    }

    private HttpRequest returnRequest(long loanId) {
        return post("/loans/" + loanId + "/return", "");
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /** Sends one request per thread, all released at the same time; returns the statuses in request order. */
    private List<Integer> sendTogether(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (HttpRequest request : requests) {
            results.add(executor.submit(() -> {
                start.await();
                return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        return statuses;
    }
}
