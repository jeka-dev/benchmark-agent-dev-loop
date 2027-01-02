package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Many people borrow the same book at the same moment, over real HTTP and for many rounds. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int BORROWERS = 16;
    private static final int ROUNDS = 50;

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

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

                List<Integer> statuses = atTheSameMoment(executor, borrowRequests(client, round, bookId));

                assertOneWinner(round, statuses);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
                assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
            }
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1)) {
            for (int round = 0; round < ROUNDS; round++) {
                if (openLoans().isEmpty()) {
                    assertThat(post(client, "/books/" + bookId + "/loans", "{\"borrower\": \"first\"}"))
                            .isEqualTo(201);
                }
                long openLoanId = openLoans().getFirst().getId();
                List<Callable<Integer>> requests = borrowRequests(client, round, bookId);
                requests.add(() -> post(client, "/loans/" + openLoanId + "/return", ""));

                List<Integer> statuses = new ArrayList<>(atTheSameMoment(executor, requests));

                assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
                // A borrow handled before the return rightly gets a 409, so there may be no winner.
                assertThat(statuses).as("round %d", round).isSubsetOf(201, 409).hasSize(BORROWERS);
                int winners = Collections.frequency(statuses, 201);
                assertThat(winners).as("winners in round %d", round).isLessThanOrEqualTo(1);
                assertThat(openLoans()).as("open loans after round %d", round).hasSize(winners);
                assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(winners == 0);
            }
        }
    }

    private static void assertOneWinner(int round, List<Integer> statuses) {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.add(201);
        assertThat(statuses).as("statuses in round %d", round).containsExactlyInAnyOrderElementsOf(expected);
    }

    private List<Loan> openLoans() {
        return loans.findAll().stream().filter(loan -> !loan.isReturned()).toList();
    }

    private List<Callable<Integer>> borrowRequests(HttpClient client, int round, long bookId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // Different people every time, so that the limit of 3 loans never interferes.
            String body = "{\"borrower\": \"reader-" + round + "-" + i + "\"}";
            requests.add(() -> post(client, "/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    private static List<Integer> atTheSameMoment(ExecutorService executor, List<Callable<Integer>> requests)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> synchronizedRequests = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            synchronizedRequests.add(() -> {
                start.await();
                return request.call();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : executor.invokeAll(synchronizedRequests)) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private int post(HttpClient client, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return client.send(request, BodyHandlers.discarding()).statusCode();
    }
}
