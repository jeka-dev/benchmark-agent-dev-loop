package com.example.library;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that a book borrowed by several people at the very same moment goes to exactly one of them. Requests go through
 * a real server, and are repeated because a race does not show up every time.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int BORROWERS = 16;

    private static final int ROUNDS = 30;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void stopThreads() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        List<String> failures = new ArrayList<>();
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.createBook("Book " + round, "Author").getId();

            List<Integer> statuses = postTogether(borrowRequests(bookId, round));

            if (count(statuses, 201) != 1 || count(statuses, 409) != BORROWERS - 1) {
                failures.add("round " + round + ": " + statuses);
            }
        }
        assertEquals(List.of(), failures);
        assertEquals(ROUNDS, loans.count());
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsReturned() throws Exception {
        List<String> failures = new ArrayList<>();
        int borrowed = 0;
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = library.createBook("Book " + round, "Author").getId();
            long loanId = library.borrowBook(bookId, "first-" + round).getId();
            List<HttpRequest> requests = borrowRequests(bookId, round);
            requests.addFirst(post("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = postTogether(requests);

            int returnStatus = statuses.getFirst();
            List<Integer> borrowStatuses = statuses.subList(1, statuses.size());
            long created = count(borrowStatuses, 201);
            borrowed += (int) created;
            // Nobody gets the book if all the requests are handled before its return
            boolean available = library.getBook(bookId).isAvailable();
            if (returnStatus != 200 || created > 1 || count(borrowStatuses, 409) != BORROWERS - created
                    || available != (created == 0)) {
                failures.add("round " + round + ": " + statuses + ", available: " + available);
            }
        }
        assertEquals(List.of(), failures);
        assertTrue(borrowed > 0, "No round had a borrow just after the return");
    }

    private List<HttpRequest> borrowRequests(long bookId, int round) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // A new name each time, so that the limit of loans per borrower plays no role
            requests.add(post("/books/" + bookId + "/loans", "{\"borrower\": \"reader-" + round + "-" + i + "\"}"));
        }
        return requests;
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /** Sends all the requests at the same moment, and returns their statuses in the same order. */
    private List<Integer> postTogether(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (HttpRequest request : requests) {
            responses.add(executor.submit(() -> {
                start.await();
                return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
    }

    private static long count(List<Integer> statuses, int status) {
        return Collections.frequency(statuses, status);
    }

}
