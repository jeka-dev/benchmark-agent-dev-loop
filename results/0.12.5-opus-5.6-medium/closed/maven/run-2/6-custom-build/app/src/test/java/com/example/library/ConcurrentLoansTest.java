package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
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
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends truly simultaneous requests to the real server, many times over, since a race only shows up sometimes. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans;DB_CLOSE_DELAY=-1")
class ConcurrentLoansTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 20;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LoanService loanService;

    @AfterAll
    static void shutDown() {
        EXECUTOR.shutdownNow();
        HTTP.close();
    }

    @Test
    void exactlyOneSimultaneousBorrowerGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

            List<Integer> statuses = sendSimultaneously(borrowRequests(bookId, BORROWERS));

            assertThat(statuses).as("round %d", round)
                    .containsOnly(201, 409)
                    .containsOnlyOnce(201);
            assertThat(activeLoans(bookId)).isEqualTo(1);
        }
    }

    @Test
    void bookReturnedTwiceWhileOthersBorrowItIsLentOnlyOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
            long loanId = loanService.borrowBook(bookId, "Previous borrower").id();
            HttpRequest returnRequest = post("/loans/" + loanId + "/return", "");
            List<HttpRequest> requests = new ArrayList<>(Collections.nCopies(2, returnRequest));
            requests.addAll(borrowRequests(bookId, BORROWERS));

            List<Integer> statuses = sendSimultaneously(requests);

            assertThat(statuses.subList(0, 2)).as("returns, round %d", round).containsExactlyInAnyOrder(200, 409);
            List<Integer> borrows = statuses.subList(2, statuses.size());
            // All borrowers may have come before the return, so possibly nobody gets the book
            assertThat(borrows).as("borrows, round %d", round).isSubsetOf(201, 409);
            int lent = Collections.frequency(borrows, 201);
            assertThat(lent).as("books lent, round %d", round).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).isEqualTo(lent);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(lent == 0);
        }
    }

    private List<HttpRequest> borrowRequests(long bookId, int count) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            // Names are unique per book, to stay clear of the limit of loans per borrower
            requests.add(post("/books/" + bookId + "/loans",
                    "{\"borrower\": \"Borrower %d of book %d\"}".formatted(i, bookId)));
        }
        return requests;
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
    }

    /** Returns the statuses in the order of the requests. */
    private static List<Integer> sendSimultaneously(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> calls = new ArrayList<>();
        for (HttpRequest request : requests) {
            calls.add(() -> {
                start.await(10, TimeUnit.SECONDS);
                return HTTP.send(request, BodyHandlers.discarding()).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : EXECUTOR.invokeAll(calls)) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> !loan.isReturned() && isFor(loan, bookId))
                .count();
    }

    private static boolean isFor(Loan loan, long bookId) {
        return loan.getBook().getId() == bookId;
    }
}
