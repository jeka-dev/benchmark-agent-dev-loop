package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Sends simultaneous requests to a real server, repeatedly because a race does not show up every time. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 20;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LoanService loanService;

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
    void exactlyOneSimultaneousBorrowerGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        for (int round = 1; round <= ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();

            List<Integer> statuses = sendTogether(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
        }
    }

    @Test
    void atMostOneBorrowerGetsABookBeingReturned() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();
            long loanId = loanService.borrow(bookId, "First " + round).id();
            List<HttpRequest> requests = borrowRequests(bookId, round);
            requests.add(post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = sendTogether(requests);

            assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            assertThat(Collections.frequency(statuses, 201)).as("201s in round %d", round).isLessThanOrEqualTo(1);
            boolean borrowed = statuses.contains(201);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(!borrowed);
        }
    }

    private List<HttpRequest> borrowRequests(long bookId, int round) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            requests.add(post("/books/" + bookId + "/loans", "{\"borrower\": \"Borrower " + round + "-" + i + "\"}"));
        }
        return requests;
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /** Returns the status codes, in the order of the requests. */
    private List<Integer> sendTogether(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (HttpRequest request : requests) {
            responses.add(executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return client.send(request, BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get(30, TimeUnit.SECONDS));
        }
        return statuses;
    }
}
