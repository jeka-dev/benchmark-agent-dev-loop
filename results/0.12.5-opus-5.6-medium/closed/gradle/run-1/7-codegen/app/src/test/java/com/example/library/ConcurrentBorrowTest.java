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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Races requests over real HTTP; repeated because a race does not show up every time. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 50;
    private static final int PEOPLE = 20;

    @Value("${local.server.port}")
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(PEOPLE + 1);

    @AfterEach
    void stop() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void onlyOneOfSeveralPeopleGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();

            List<Integer> statuses = race(borrowers(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnly(201, 409);
            assertThat(Collections.frequency(statuses, 201)).as("201s in round %d", round).isEqualTo(1);
        }
    }

    @Test
    void atMostOnePersonGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = createBook();
            long loanId = idOf(post("/books/" + bookId + "/loans", "{\"borrower\": \"First " + round + "\"}"));
            List<Callable<Integer>> requests = borrowers(bookId, round);
            requests.add(() -> post("/loans/" + loanId + "/return", "").statusCode());

            List<Integer> statuses = race(requests);

            assertThat(statuses.removeLast()).as("return in round %d", round).isEqualTo(200);
            assertThat(statuses).as("round %d", round).isSubsetOf(201, 409);
            assertThat(Collections.frequency(statuses, 201)).as("201s in round %d", round).isLessThanOrEqualTo(1);
        }
    }

    private List<Callable<Integer>> borrowers(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) {
            String body = "{\"borrower\": \"Person " + round + "-" + i + "\"}";
            requests.add(() -> post("/books/" + bookId + "/loans", body).statusCode());
        }
        return requests;
    }

    /** Sends all the requests at the same moment and returns their statuses, in order. */
    private List<Integer> race(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            results.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private long createBook() throws Exception {
        return idOf(post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}"));
    }

    private static long idOf(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(201);
        Number id = JsonPath.read(response.body(), "$.id");
        return id.longValue();
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
