package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Sends simultaneous requests to the real HTTP server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrencyTest {

    private static final int ROUNDS = 50;
    private static final int CLIENTS = 16;

    @LocalServerPort
    int port;

    @Autowired
    LibraryService library;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    PlatformTransactionManager transactionManager;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        assertOnlyOneSucceeds(201, round -> {
            long bookId = library.createBook("Book " + round, "Someone").id();
            return client -> request("/books/" + bookId + "/loans",
                    "{\"borrower\": \"Borrower %d-%d\"}".formatted(round, client));
        });
        assertThat(loans.count()).isEqualTo(ROUNDS);
    }

    @Test
    void onlyOneOfSimultaneousReturnsSucceeds() throws Exception {
        assertOnlyOneSucceeds(200, round -> {
            long bookId = library.createBook("Book " + round, "Someone").id();
            long loanId = library.borrowBook(bookId, "Alice").id();
            return client -> request("/loans/" + loanId + "/return", "");
        });
    }

    /** Otherwise the book would be lent to two people at the same time. */
    @Test
    void lateDuplicateReturnDoesNotReleaseTheBookOfTheNextBorrower() {
        long bookId = library.createBook("Dune", "Frank Herbert").id();
        long loanId = library.borrowBook(bookId, "Alice").id();

        assertThatThrownBy(() -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            loans.findById(loanId).orElseThrow(); // this return has read the loan, not returned yet...
            CompletableFuture.runAsync(() -> {    // ...when other requests return the book and borrow it again
                library.returnLoan(loanId);
                library.borrowBook(bookId, "Bob");
            }).join();
            library.returnLoan(loanId);
        })).isInstanceOf(ConcurrencyFailureException.class); // 409

        assertThat(library.getBook(bookId).available()).isFalse();
    }

    private void assertOnlyOneSucceeds(int successStatus, IntFunction<IntFunction<HttpRequest>> rounds)
            throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(CLIENTS - 1, 409));
        expected.add(0, successStatus);
        CyclicBarrier start = new CyclicBarrier(CLIENTS);
        try (HttpClient http = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(CLIENTS)) {
            for (int round = 0; round < ROUNDS; round++) {
                IntFunction<HttpRequest> requests = rounds.apply(round);
                List<Future<Integer>> responses = new ArrayList<>();
                for (int client = 0; client < CLIENTS; client++) {
                    HttpRequest request = requests.apply(client);
                    responses.add(executor.submit(() -> {
                        start.await();
                        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : responses) {
                    statuses.add(response.get());
                }
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            }
        }
    }

    private HttpRequest request(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }
}
