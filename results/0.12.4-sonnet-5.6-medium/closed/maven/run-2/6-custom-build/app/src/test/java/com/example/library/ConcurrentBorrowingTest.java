package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many different people borrowing the same book at once, over real HTTP connections. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowingTest {

    /** More than the database connection pool holds, so that requests also queue for connections. */
    private static final int BORROWERS = 50;
    private static final int ROUNDS = 40;

    @LocalServerPort
    int port;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void onlyOneOfManySimultaneousBorrowersGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                String created = post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}").body();
                long bookId = JsonPath.<Number>read(created, "$.id").longValue();
                long loansBefore = loans.count();
                var barrier = new CyclicBarrier(BORROWERS);
                String prefix = "reader-" + round + "-";

                var requests = IntStream.range(0, BORROWERS)
                        .mapToObj(i -> executor.submit(() -> {
                            barrier.await(10, TimeUnit.SECONDS);
                            return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + prefix + i + "\"}")
                                    .statusCode();
                        }))
                        .toList();
                var statuses = new ArrayList<Integer>();
                for (Future<Integer> request : requests) {
                    statuses.add(request.get(30, TimeUnit.SECONDS));
                }

                var expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans saved in round %d", round).isEqualTo(loansBefore + 1);
            }
        }
    }

    private HttpResponse<String> post(String path, String json) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
