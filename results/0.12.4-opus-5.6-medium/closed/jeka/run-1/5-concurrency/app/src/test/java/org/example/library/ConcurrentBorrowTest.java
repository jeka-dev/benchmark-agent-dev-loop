package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Many people want the same book at the same moment, through the real HTTP server. Repeated, as races are random. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 100;
    private static final int PEOPLE = 16;

    @Value("${local.server.port}")
    int port;

    @Autowired
    LibraryService library;

    @Autowired
    LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void exactlyOneOfManyPeopleGetsTheBook() throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = library.createBook("Book " + round, "Someone").getId();
                long loansBefore = loans.count();

                List<Integer> statuses = postTogether(executor, borrowRequests(bookId, round));

                List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count() - loansBefore).isEqualTo(1);
                assertThat(library.getBook(bookId).isAvailable()).isFalse();
            }
        }
    }

    @Test
    void atMostOnePersonGetsABookBeingReturned() throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(PEOPLE + 1)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = library.createBook("Returned " + round, "Someone").getId();
                long loanId = library.borrowBook(bookId, "first-" + round).getId();
                List<HttpRequest> requests = borrowRequests(bookId, round);
                requests.addFirst(post("/loans/" + loanId + "/return", ""));

                List<Integer> statuses = postTogether(executor, requests);

                assertThat(statuses.getFirst()).as("return, round %d", round).isEqualTo(200);
                List<Integer> borrows = statuses.subList(1, statuses.size());
                assertThat(borrows).as("round %d", round).containsOnly(borrows.contains(201)
                        ? new Integer[] {201, 409} : new Integer[] {409});
                long borrowed = borrows.stream().filter(status -> status == 201).count();
                assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
                assertThat(library.getBook(bookId).isAvailable()).isEqualTo(borrowed == 0);
            }
        }
    }

    private List<HttpRequest> borrowRequests(long bookId, int round) {
        List<HttpRequest> requests = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) {
            // Distinct names, so that the limit of loans per borrower plays no role
            requests.add(post("/books/" + bookId + "/loans", "{\"borrower\": \"p" + round + "-" + i + "\"}"));
        }
        return requests;
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    /** Sends all the requests at once, and returns their statuses in the same order. */
    private List<Integer> postTogether(ExecutorService executor, List<HttpRequest> requests) throws Exception {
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
}
