package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends simultaneous requests to the real HTTP server, many times as a race does not show up on each attempt. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 20;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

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
    void exactlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = sendTogether(borrowRequests(bookId, round));

            assertOneLoan(statuses, round);
            assertThat(activeLoansOf(bookId)).as("loans in round %d", round).isEqualTo(1);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Book book = new Book("Dune", "Frank Herbert");
            book.setAvailable(false);
            long bookId = books.save(book).getId();
            long loanId = loans.save(new Loan(book, "Previous " + round)).getId();
            List<HttpRequest> requests = borrowRequests(bookId, round);
            requests.add(post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = sendTogether(requests);

            assertThat(statuses.removeLast()).as("status of the return").isEqualTo(200);
            int borrowed = Collections.frequency(statuses, 201);
            assertThat(statuses).as("statuses in round %d", round).allMatch(s -> s == 201 || s == 409);
            assertThat(borrowed).as("201 in round %d: %s", round, statuses).isLessThanOrEqualTo(1);
            assertThat(activeLoansOf(bookId)).isEqualTo(borrowed);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(borrowed == 0);
        }
    }

    private static void assertOneLoan(List<Integer> statuses, int round) {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.add(201);
        assertThat(statuses).as("statuses in round %d", round).containsExactlyInAnyOrderElementsOf(expected);
    }

    private long activeLoansOf(long bookId) {
        return loans.findAll().stream().filter(l -> l.getBook().getId() == bookId && !l.isReturned()).count();
    }

    private List<HttpRequest> borrowRequests(long bookId, int round) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // Distinct names, so that the limit of loans by borrower does not interfere
            requests.add(post("/books/" + bookId + "/loans", "{\"borrower\": \"Reader " + round + "-" + i + "\"}"));
        }
        return requests;
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /** Returns the statuses in the order of the requests. */
    private List<Integer> sendTogether(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> calls = new ArrayList<>();
        for (HttpRequest request : requests) {
            calls.add(() -> {
                start.await();
                return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : executor.invokeAll(calls)) {
            statuses.add(future.get());
        }
        return statuses;
    }
}
