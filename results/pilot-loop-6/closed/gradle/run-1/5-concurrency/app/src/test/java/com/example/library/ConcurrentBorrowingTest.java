package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Races simultaneous requests against a real server, repeatedly since a race does not show every time. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    private final HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private LoanRepository loans;

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
        client.close();
    }

    @Test
    void exactlyOneOfSeveralSimultaneousBorrowersGetsTheBook() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            int bookId = createBook();

            List<Integer> statuses = postSimultaneously(borrowRequests(bookId, round));

            assertThat(statuses).as("round %d", round).containsOnlyOnce(201).containsOnly(201, 409);
            assertThat(isAvailable(bookId)).isFalse();
            assertThat(activeLoans()).as("active loans after round %d", round).isEqualTo(round);
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            int bookId = createBook();
            long activeBefore = activeLoans();
            String loan = post("/books/" + bookId + "/loans", "{\"borrower\": \"first-" + round + "\"}").body();
            int loanId = JsonPath.read(loan, "$.id");
            List<Request> requests = borrowRequests(bookId, 1_000 + round);
            requests.addFirst(new Request("/loans/" + loanId + "/return", ""));

            List<Integer> statuses = postSimultaneously(requests);

            assertThat(statuses.getFirst()).as("return in round %d", round).isEqualTo(200);
            List<Integer> borrowings = statuses.subList(1, statuses.size());
            assertThat(borrowings).as("round %d", round).containsAnyOf(201, 409).isSubsetOf(201, 409);
            long borrowed = borrowings.stream().filter(status -> status == 201).count();
            assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(isAvailable(bookId)).isEqualTo(borrowed == 0);
            assertThat(activeLoans() - activeBefore).isEqualTo(borrowed);
        }
    }

    private record Request(String path, String body) {
    }

    private static List<Request> borrowRequests(int bookId, int round) {
        List<Request> requests = new ArrayList<>();
        for (int i = 1; i <= BORROWERS; i++) {
            // Different people each time, so that the limit of loans per borrower plays no role.
            requests.add(new Request("/books/" + bookId + "/loans",
                    "{\"borrower\": \"person-%d-%d\"}".formatted(round, i)));
        }
        return requests;
    }

    private List<Integer> postSimultaneously(List<Request> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (Request request : requests) {
            results.add(executor.submit(() -> {
                start.await();
                return post(request.path(), request.body()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private int createBook() throws Exception {
        return JsonPath.read(post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}").body(), "$.id");
    }

    private boolean isAvailable(int bookId) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/books/" + bookId)).build();
        return JsonPath.read(client.send(request, BodyHandlers.ofString()).body(), "$.available");
    }

    private long activeLoans() {
        return loans.findAll().stream().filter(loan -> !loan.isReturned()).count();
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return client.send(request, BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
