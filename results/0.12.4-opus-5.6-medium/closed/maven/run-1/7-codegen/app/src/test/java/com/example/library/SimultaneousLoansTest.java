package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Different people borrowing the same book at the same moment, through the real HTTP server. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:simultaneous-loans;DB_CLOSE_DELAY=-1")
class SimultaneousLoansTest {

    private static final int BORROWERS = 32;

    @LocalServerPort
    private int port;

    @RepeatedTest(10)
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            long bookId = idOf(post(client, "/books", "{\"title\": \"Dune\", \"author\": \"Herbert\"}"));

            // Twice, as a returned book must be protected just like a new one.
            for (int round = 0; round < 2; round++) {
                List<HttpResponse<String>> responses = borrowTogether(client, executor, bookId, round);

                List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
                expected.addFirst(201);
                assertThat(responses.stream().map(HttpResponse::statusCode).sorted().toList()).isEqualTo(expected);

                HttpResponse<String> winner =
                        responses.stream().filter(r -> r.statusCode() == 201).findFirst().orElseThrow();
                assertThat(post(client, "/loans/" + idOf(winner) + "/return", "").statusCode()).isEqualTo(200);
            }
        }
    }

    private List<HttpResponse<String>> borrowTogether(
            HttpClient client, ExecutorService executor, long bookId, int round) throws Exception {
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Future<HttpResponse<String>>> pending = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Reader %d-%d\"}".formatted(round, i);
            pending.add(executor.submit(() -> {
                start.await();
                return post(client, "/books/" + bookId + "/loans", body);
            }));
        }
        List<HttpResponse<String>> responses = new ArrayList<>();
        for (Future<HttpResponse<String>> response : pending) {
            responses.add(response.get());
        }
        return responses;
    }

    private HttpResponse<String> post(HttpClient client, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return client.send(request, BodyHandlers.ofString());
    }

    private static long idOf(HttpResponse<String> response) {
        return JsonPath.<Number>read(response.body(), "$.id").longValue();
    }
}
