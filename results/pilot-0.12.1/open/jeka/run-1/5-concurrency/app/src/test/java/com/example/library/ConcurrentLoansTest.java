package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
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
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Sends simultaneous requests about the same book to the real HTTP server. Repeated, as a race condition doesn't show up
 * every time.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans;DB_CLOSE_DELAY=-1")
class ConcurrentLoansTest {

    private static final int BORROWERS = 24;

    private static final HttpClient CLIENT = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @LocalServerPort
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private LoanRepository loans;

    @RepeatedTest(30)
    void onlyOneBorrowerGetsTheBook() throws Exception {
        long bookId = library.addBook("Dune", "Frank Herbert").getId();
        long loansBefore = loans.count();

        List<Integer> statuses = runConcurrently(borrowings(bookId));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(loansBefore + 1);
        assertThat(library.getBook(bookId).isAvailable()).isFalse();
    }

    @RepeatedTest(30)
    void atMostOneBorrowerGetsTheBookWhileItIsReturned() throws Exception {
        long bookId = library.addBook("Dune", "Frank Herbert").getId();
        long loanId = library.borrowBook(bookId, "First borrower " + bookId).getId();
        List<Callable<Integer>> requests = borrowings(bookId);
        for (int i = 0; i < 4; i++) {
            requests.add(() -> post("/loans/" + loanId + "/return", ""));
        }
        Collections.shuffle(requests);

        List<Integer> statuses = runConcurrently(requests);

        assertThat(statuses).isSubsetOf(200, 201, 409).containsOnlyOnce(200);
        long borrowed = statuses.stream().filter(status -> status == 201).count();
        assertThat(borrowed).isLessThanOrEqualTo(1);
        assertThat(library.getBook(bookId).isAvailable()).isEqualTo(borrowed == 0);
    }

    /** One request per borrower. The names are unique, so that the limit of loans per borrower doesn't interfere. */
    private List<Callable<Integer>> borrowings(long bookId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower %d of book %d\"}".formatted(i, bookId);
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    private int post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> request : requests) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        }
        return statuses;
    }

}
