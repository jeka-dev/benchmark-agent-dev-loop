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

/** Sends truly simultaneous requests to the real HTTP server, over many rounds to give races a chance. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:loan-concurrency")
class LoanConcurrencyTest {

    private static final int ROUNDS = 100;
    private static final int PEOPLE = 16;

    private final ExecutorService executor = Executors.newFixedThreadPool(PEOPLE + 1);
    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void closeClients() {
        executor.shutdownNow();
        client.close();
    }

    @Test
    void exactlyOnePersonBorrowsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Someone")).getId();

            List<Integer> statuses = simultaneously(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round)
                    .containsOnlyOnce(201)
                    .containsOnly(201, 409);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
        }
    }

    @Test
    void atMostOnePersonBorrowsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Someone")).getId();
            HttpResponse<String> loan = send(borrowRequest(bookId, "first-" + round));
            assertThat(loan.statusCode()).isEqualTo(201);
            int loanId = JsonPath.read(loan.body(), "$.id");
            List<HttpRequest> requests = borrowRequests(bookId, round);
            requests.add(HttpRequest.newBuilder(uri("/loans/" + loanId + "/return"))
                    .POST(BodyPublishers.noBody())
                    .build());

            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.removeLast()).as("return, round %d", round).isEqualTo(200);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(borrowed).as("successful borrows, round %d", round).isLessThanOrEqualTo(1);
            assertThat(statuses).containsOnly(borrowed == 1 ? new Integer[] {201, 409} : new Integer[] {409});
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(borrowed == 0);
        }
    }

    private List<HttpRequest> borrowRequests(long bookId, int round) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int person = 0; person < PEOPLE; person++) {
            // Everyone is a different borrower, so the limit per borrower never explains a 409.
            requests.add(borrowRequest(bookId, "person-" + round + "-" + person));
        }
        return requests;
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(uri("/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
    }

    /** Returns the statuses in the order of the requests. */
    private List<Integer> simultaneously(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> calls = new ArrayList<>();
        for (HttpRequest request : requests) {
            calls.add(() -> {
                start.await();
                return send(request).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : executor.invokeAll(calls)) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
