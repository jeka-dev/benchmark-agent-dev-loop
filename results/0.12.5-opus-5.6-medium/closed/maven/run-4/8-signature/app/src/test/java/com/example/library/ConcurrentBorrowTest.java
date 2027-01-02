package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Different people going for the same book at the same moment, over real HTTP, for many rounds. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "spring.datasource.url=jdbc:h2:mem:concurrent")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 25;
    private static final int PEOPLE = 16;

    @LocalServerPort
    private int port;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(PEOPLE);

    @AfterEach
    void close() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            int bookId = createBook();
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < PEOPLE; i++) {
                paths.add("/books/" + bookId + "/loans");
            }

            List<Integer> statuses = postTogether(paths, round);

            assertThat(statuses).as("round %d", round).containsOnly(201, 409).containsOnlyOnce(201);
        }
    }

    @Test
    void atMostOnePersonGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            int bookId = createBook();
            String borrowPath = "/books/" + bookId + "/loans";
            int loanId = idOf(post(borrowPath, "{\"borrower\": \"first-" + round + "\"}"));
            List<String> paths = new ArrayList<>(List.of("/loans/" + loanId + "/return"));
            while (paths.size() < PEOPLE) {
                paths.add(borrowPath);
            }

            List<Integer> statuses = postTogether(paths, round);

            assertThat(statuses.getFirst()).as("return, round %d", round).isEqualTo(200);
            List<Integer> borrows = statuses.subList(1, statuses.size());
            assertThat(borrows).as("round %d", round).isSubsetOf(201, 409);
            assertThat(borrows).as("round %d", round).filteredOn(status -> status == 201).hasSizeLessThan(2);
        }
    }

    /** Sends one request per path, each from a different person, all released at once. */
    private List<Integer> postTogether(List<String> paths, int round) throws Exception {
        CyclicBarrier start = new CyclicBarrier(paths.size());
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < paths.size(); i++) {
            String path = paths.get(i);
            String body = "{\"borrower\": \"person-" + round + "-" + i + "\"}";
            futures.add(executor.submit(() -> {
                start.await();
                return post(path, body).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        return statuses;
    }

    private int createBook() throws Exception {
        return idOf(post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}"));
    }

    private static int idOf(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(201);
        return JsonPath.read(response.body(), "$.id");
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
