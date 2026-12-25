package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** Sends requests at the very same moment to the real HTTP server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrencyTest {

    private static final int ROUNDS = 50;
    private static final int CLIENTS = 16;

    @Value("${local.server.port}")
    int port;

    @Autowired
    LibraryService library;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    PlatformTransactionManager transactionManager;

    private final HttpClient client = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(CLIENTS);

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
    void lendsBookToExactlyOneOfSimultaneousBorrowers() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.addBook("Dune", "Herbert").getId();
            List<HttpRequest> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                requests.add(borrow(bookId, "round " + round + " borrower " + i));
            }

            List<Integer> statuses = sendTogether(requests);

            assertThat(statuses).as("round %d", round).containsOnly(201, 409);
            assertThat(Collections.frequency(statuses, 201)).as("round %d", round).isEqualTo(1);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(1);
        }
    }

    @Test
    void neverLendsBookTwiceWhenReturnedSimultaneously() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.addBook("Dune", "Herbert").getId();
            long loanId = library.borrowBook(bookId, "round " + round + " first").getId();
            List<HttpRequest> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS / 2; i++) {
                requests.add(post("/loans/" + loanId + "/return", ""));
                requests.add(borrow(bookId, "round " + round + " borrower " + i));
            }

            List<Integer> statuses = sendTogether(requests);

            assertThat(statuses).as("round %d", round).containsAnyOf(200).isSubsetOf(200, 201, 409);
            assertThat(Collections.frequency(statuses, 200)).as("returns of round %d", round).isEqualTo(1);
            assertThat(Collections.frequency(statuses, 201)).as("loans of round %d", round).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).as("round %d", round)
                    .isEqualTo(library.getBook(bookId).isAvailable() ? 0 : 1);
        }
    }

    /** The same race, with a forced order: a slow second return must not release the book from its new borrower. */
    @Test
    void lateReturnDoesNotReleaseBookFromNewBorrower() {
        long bookId = library.addBook("Dune", "Herbert").getId();
        long loanId = library.borrowBook(bookId, "Alice").getId();
        TransactionTemplate slow = new TransactionTemplate(transactionManager);
        TransactionTemplate meanwhile = new TransactionTemplate(transactionManager);
        meanwhile.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> slow.executeWithoutResult(status -> {
            Loan stale = loans.findById(loanId).orElseThrow();
            meanwhile.executeWithoutResult(s -> library.returnLoan(loanId));
            library.borrowBook(bookId, "Bob");
            stale.giveBack();
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(library.getBook(bookId).isAvailable()).isFalse();
        assertThat(activeLoans(bookId)).isEqualTo(1);
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }

    private List<Integer> sendTogether(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (HttpRequest request : requests) {
            responses.add(executor.submit(() -> {
                start.await();
                return client.send(request, BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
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
