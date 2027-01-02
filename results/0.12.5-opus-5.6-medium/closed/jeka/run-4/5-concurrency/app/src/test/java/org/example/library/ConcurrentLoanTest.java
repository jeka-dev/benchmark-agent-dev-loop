package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Sends simultaneous requests to the real HTTP server; repeated, because a race does not show up every time. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentLoanTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.close();
        client.close();
    }

    @Test
    void lendsBookToExactlyOneOfSimultaneousBorrowers() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS, 409));
        expected.set(0, 201);

        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.createBook("Book " + round, "Someone").getId();

            List<Integer> statuses = sendTogether(borrowRequests(bookId));

            assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(1);
        }
    }

    @Test
    void lendsBookAtMostOnceWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.createBook("Book " + round, "Someone").getId();
            long loanId = library.borrowBook(bookId, "First " + round).getId();
            List<String> paths = borrowRequests(bookId);
            paths.add("/loans/" + loanId + "/return");

            List<Integer> statuses = sendTogether(paths);

            assertThat(statuses.removeLast()).as("return, round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).allMatch(status -> status == 201 || status == 409);
            long lent = statuses.stream().filter(status -> status == 201).count();
            assertThat(lent).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(lent);
            assertThat(library.getBook(bookId).isAvailable()).as("round %d", round).isEqualTo(lent == 0);
        }
    }

    private static List<String> borrowRequests(long bookId) {
        return new ArrayList<>(Collections.nCopies(BORROWERS, "/books/" + bookId + "/loans"));
    }

    /** Sends one POST per path, each with its own borrower, all released at the same moment. */
    private List<Integer> sendTogether(List<String> paths) throws Exception {
        CyclicBarrier start = new CyclicBarrier(paths.size());
        List<Callable<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < paths.size(); i++) {
            // Distinct borrowers in each request, so that the limit of loans per borrower plays no part
            String body = "{\"borrower\": \"" + paths.get(i) + " " + i + "\"}";
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + paths.get(i)))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            calls.add(() -> {
                start.await();
                return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> status : executor.invokeAll(calls)) {
            statuses.add(status.get());
        }
        return statuses;
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }
}
