package org.example.library;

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
import org.example.library.loan.LoanRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Sends simultaneous requests to a real server, on its own database. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int BORROWERS = 16;

    /** A race does not show up each time, so it is run many times. */
    private static final int ROUNDS = 50;

    @Value("${local.server.port}")
    int port;

    @Autowired
    LoanRepository loans;

    @Test
    void lendsBookToExactlyOneOfSimultaneousBorrowers() throws Exception {
        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                HttpResponse<String> book = post(client, "/books", """
                        {"title": "Dune", "author": "Frank Herbert"}""");
                Number bookId = JsonPath.read(book.body(), "$.id");

                List<Integer> statuses = borrowSimultaneously(client, executor, bookId, round);

                assertThat(statuses).as("round %d", round).containsOnly(201, 409);
                assertThat(Collections.frequency(statuses, 201)).as("loans of round %d", round).isEqualTo(1);
                assertThat(loans.count()).isEqualTo(round);
            }
        }
    }

    /** The borrowers are different people, so that the limit of loans per borrower does not refuse any of them. */
    private List<Integer> borrowSimultaneously(
            HttpClient client, ExecutorService executor, Number bookId, int round) throws Exception {
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Callable<Integer>> borrowings = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower %d of round %d\"}".formatted(i, round);
            borrowings.add(() -> {
                start.await();
                return post(client, "/books/" + bookId + "/loans", body).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> status : executor.invokeAll(borrowings)) {
            statuses.add(status.get());
        }
        return statuses;
    }

    private HttpResponse<String> post(HttpClient client, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
