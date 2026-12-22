package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

/** Sends simultaneous requests to a real server, many times as a race condition doesn't show up every time. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans")
class ConcurrentLoanTest {

    private static final int REQUESTS = 16;
    private static final int ROUNDS = 50;

    private static HttpClient client;
    private static ExecutorService executor;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeAll
    static void start() {
        client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        executor = Executors.newFixedThreadPool(REQUESTS);
    }

    @AfterAll
    static void stop() {
        executor.close();
        client.close();
    }

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @RepeatedTest(ROUNDS)
    void onlyOneOfSeveralPeopleBorrowsTheBook() throws Exception {
        Book book = books.save(new Book("Dune", "Frank Herbert"));

        List<Integer> statuses = sendTogether(i -> borrowRequest(book, "Person " + i));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
        assertThat(isAvailable(book)).isFalse();
    }

    @RepeatedTest(ROUNDS)
    void onlyOneRequestReturnsTheLoan() throws Exception {
        Book book = new Book("Dune", "Frank Herbert");
        Loan loan = new Loan(book, "Alice");
        books.save(book);
        long loanId = loans.save(loan).getId();

        List<Integer> statuses = sendTogether(i -> returnRequest(loanId));

        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
        assertThat(isAvailable(book)).isTrue();
    }

    /** The book is returned while others try to borrow it: at most one of them gets it. */
    @RepeatedTest(ROUNDS)
    void atMostOnePersonBorrowsTheBookWhileItIsReturned() throws Exception {
        Book book = new Book("Dune", "Frank Herbert");
        Loan loan = new Loan(book, "Alice");
        books.save(book);
        long loanId = loans.save(loan).getId();

        List<Integer> statuses = sendTogether(
                i -> i % 4 == 0 ? returnRequest(loanId) : borrowRequest(book, "Person " + i));

        assertThat(statuses).containsOnlyOnce(200).isSubsetOf(200, 201, 409);
        long activeLoans = loans.findAll().stream().filter(l -> !l.isReturned()).count();
        assertThat(activeLoans).isLessThanOrEqualTo(1).isEqualTo(statuses.stream().filter(s -> s == 201).count());
        assertThat(isAvailable(book)).isEqualTo(activeLoans == 0);
    }

    /** Returns the status of each response. */
    private List<Integer> sendTogether(IntFunction<HttpRequest> requests) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(REQUESTS);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            HttpRequest request = requests.apply(i);
            futures.add(executor.submit(() -> {
                barrier.await();
                return client.send(request, BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        return statuses;
    }

    private HttpRequest borrowRequest(Book book, String borrower) {
        return post("/books/" + book.getId() + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpRequest returnRequest(long loanId) {
        return post("/loans/" + loanId + "/return", "");
    }

    private HttpRequest post(String path, String json) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
    }

    private boolean isAvailable(Book book) {
        return books.findById(book.getId()).orElseThrow().isAvailable();
    }
}
