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

/** Races simultaneous requests over real HTTP, many times over because a race may only show up now and then. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentLoanTest {

    private static final int ROUNDS = 30;
    private static final int CLIENTS = 20;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService clients = Executors.newFixedThreadPool(CLIENTS);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void stopClients() {
        clients.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOneOfTheSimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            List<HttpRequest> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                requests.add(borrow(bookId, "round-" + round + "-borrower-" + i));
            }

            List<Integer> statuses = sendTogether(requests);

            assertThat(statuses).as("round %d", round).containsOnlyOnce(201).containsOnly(201, 409);
            assertThat(activeLoans(bookId)).as("active loans in round %d", round).isEqualTo(1);
        }
    }

    @Test
    void borrowingWhileTheBookIsBeingReturnedNeverLendsItTwice() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            HttpResponse<String> firstLoan = send(borrow(bookId, "round-" + round + "-first"));
            Number loanId = JsonPath.read(firstLoan.body(), "$.id");
            List<HttpRequest> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS / 2; i++) {
                requests.add(post("/loans/" + loanId + "/return", ""));
            }
            for (int i = 0; i < CLIENTS / 2; i++) {
                requests.add(borrow(bookId, "round-" + round + "-borrower-" + i));
            }

            List<Integer> statuses = sendTogether(requests);

            List<Integer> returns = statuses.subList(0, CLIENTS / 2);
            List<Integer> borrows = statuses.subList(CLIENTS / 2, CLIENTS);
            assertThat(returns).as("returns in round %d", round).containsOnlyOnce(200).containsOnly(200, 409);
            assertThat(borrows).as("borrows in round %d", round).isSubsetOf(201, 409);
            // Every borrower may have come before the return, so nobody getting the book is fine; two is not.
            int lent = Collections.frequency(borrows, 201);
            assertThat(lent).as("borrowers served in round %d", round).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).as("active loans in round %d", round).isEqualTo(lent);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(lent == 0);
        }
    }

    private long createBook() {
        return books.save(new Book("Dune", "Frank Herbert")).getId();
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }

    /** Sends every request from its own thread at the same moment; returns the statuses in request order. */
    private List<Integer> sendTogether(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (HttpRequest request : requests) {
            responses.add(clients.submit(() -> {
                start.await();
                return send(request).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest borrow(long bookId, String borrower) {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }
}
