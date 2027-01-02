package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at the same moment, over real HTTP connections to the server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int PEOPLE = 50;
    private static final int ROUNDS = 40;

    @LocalServerPort
    int port;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                HttpResponse<String> created = post("/books", "{\"title\": \"Dune\", \"author\": \"Herbert\"}");
                assertThat(created.statusCode()).isEqualTo(201);
                Number bookId = JsonPath.read(created.body(), "$.id");
                long loansBefore = loans.count();

                CyclicBarrier sameMoment = new CyclicBarrier(PEOPLE);
                List<Future<Integer>> requests = new ArrayList<>();
                for (int person = 0; person < PEOPLE; person++) {
                    String body = "{\"borrower\": \"person-" + round + "-" + person + "\"}";
                    requests.add(executor.submit(() -> {
                        sameMoment.await(10, TimeUnit.SECONDS);
                        return post("/books/" + bookId + "/loans", body).statusCode();
                    }));
                }
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> request : requests) {
                    statuses.add(request.get(60, TimeUnit.SECONDS));
                }

                assertThat(statuses).as("round %d", round)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
                assertThat(loans.count()).isEqualTo(loansBefore + 1);
            }
        }
    }

    private HttpResponse<String> post(String path, String json) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
