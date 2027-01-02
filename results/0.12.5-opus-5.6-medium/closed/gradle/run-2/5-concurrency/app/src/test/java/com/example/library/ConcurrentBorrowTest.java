package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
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
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Races requests over real HTTP, repeatedly, as a race may not show up on the first attempt. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 24;

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(PEOPLE);

    @AfterEach
    void stop() {
        executor.shutdownNow();
        client.close();
    }

    @Test
    void exactlyOnePersonBorrowsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();

            List<Integer> statuses = statuses(race(borrowers(bookId, "round" + round, PEOPLE)));

            assertOneSuccess(statuses, 201);
        }
    }

    @Test
    void exactlyOnePersonBorrowsABookThatWasReturned() throws Exception {
        long bookId = createBook();
        long loanId = idOf(borrow(bookId, "first"));
        for (int round = 0; round < ROUNDS; round++) {
            assertThat(returnLoan(loanId).statusCode()).isEqualTo(200);

            List<HttpResponse<String>> responses = race(borrowers(bookId, "again" + round, PEOPLE));

            assertOneSuccess(statuses(responses), 201);
            loanId = idOf(responses.stream().filter(r -> r.statusCode() == 201).findFirst().orElseThrow());
        }
    }

    @Test
    void borrowingWhileTheBookIsBeingReturnedSucceedsAtMostOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            long loanId = idOf(borrow(bookId, "owner" + round));
            int returns = 4;
            List<Callable<HttpResponse<String>>> requests = new ArrayList<>(
                    Collections.nCopies(returns, () -> returnLoan(loanId)));
            requests.addAll(borrowers(bookId, "next" + round, PEOPLE - returns));

            List<Integer> statuses = statuses(race(requests));

            assertOneSuccess(statuses.subList(0, returns), 200);
            List<Integer> borrowStatuses = statuses.subList(returns, PEOPLE);
            assertThat(borrowStatuses).isSubsetOf(201, 409);
            long borrowed = borrowStatuses.stream().filter(s -> s == 201).count();
            assertThat(borrowed).isLessThanOrEqualTo(1);
            boolean available = JsonPath.read(send("GET", "/books/" + bookId, "").body(), "$.available");
            assertThat(available).isEqualTo(borrowed == 0);
        }
    }

    private static void assertOneSuccess(List<Integer> statuses, int success) {
        assertThat(statuses).isSubsetOf(success, 409);
        assertThat(statuses).filteredOn(s -> s == success).hasSize(1);
    }

    private List<Callable<HttpResponse<String>>> borrowers(long bookId, String prefix, int count) {
        List<Callable<HttpResponse<String>>> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String borrower = prefix + "-" + i;
            requests.add(() -> borrow(bookId, borrower));
        }
        return requests;
    }

    /** Sends all the requests at the same moment; the responses are in the order of the requests. */
    private List<HttpResponse<String>> race(List<Callable<HttpResponse<String>>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<HttpResponse<String>>> aligned = new ArrayList<>();
        for (Callable<HttpResponse<String>> request : requests) {
            aligned.add(() -> {
                start.await();
                return request.call();
            });
        }
        List<HttpResponse<String>> responses = new ArrayList<>();
        for (Future<HttpResponse<String>> response : executor.invokeAll(aligned)) {
            responses.add(response.get());
        }
        return responses;
    }

    private static List<Integer> statuses(List<HttpResponse<String>> responses) {
        return responses.stream().map(HttpResponse::statusCode).toList();
    }

    private long createBook() throws Exception {
        return idOf(send("POST", "/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}"));
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws Exception {
        return send("POST", "/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> returnLoan(long loanId) throws Exception {
        return send("POST", "/loans/" + loanId + "/return", "");
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static long idOf(HttpResponse<String> response) {
        Number id = JsonPath.read(response.body(), "$.id");
        return id.longValue();
    }
}
