package library;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Several people borrow the same book at the same moment, through real HTTP requests. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int PEOPLE = 16;

    /** A race doesn't show up each time: several rounds are needed to detect it. */
    private static final int ROUNDS = 50;

    @Value("${local.server.port}")
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void sameBook_exactlyOnePersonGetsIt() throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = createBook();

                List<Integer> statuses = atTheSameMoment(executor, borrowRequests(bookId, round, PEOPLE));

                assertEquals(1, Collections.frequency(statuses, 201), statuses::toString);
                assertEquals(PEOPLE - 1, Collections.frequency(statuses, 409), statuses::toString);
            }
        }
    }

    @Test
    void sameBook_whileItIsReturned_atMostOnePersonGetsIt() throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = createBook();
                long loanId = idOf(post("/books/" + bookId + "/loans", "{\"borrower\": \"first " + round + "\"}"));
                List<Callable<Integer>> requests = borrowRequests(bookId, round, PEOPLE - 2);
                requests.add(PEOPLE / 2, () -> post("/loans/" + loanId + "/return", "").statusCode());
                requests.add(PEOPLE / 2, () -> post("/loans/" + loanId + "/return", "").statusCode());

                List<Integer> statuses = atTheSameMoment(executor, requests);

                int borrowed = Collections.frequency(statuses, 201);
                assertTrue(borrowed <= 1, statuses::toString);
                assertEquals(1, Collections.frequency(statuses, 200), statuses::toString);
                assertEquals(PEOPLE - 1 - borrowed, Collections.frequency(statuses, 409), statuses::toString);
                // The book is available if, and only if, nobody got it
                int next = post("/books/" + bookId + "/loans", "{\"borrower\": \"next " + round + "\"}").statusCode();
                assertEquals(borrowed == 0 ? 201 : 409, next, statuses::toString);
            }
        }
    }

    private List<Callable<Integer>> borrowRequests(long bookId, int round, int count) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String body = "{\"borrower\": \"person " + round + "-" + i + "\"}";
            requests.add(() -> post("/books/" + bookId + "/loans", body).statusCode());
        }
        return requests;
    }

    private static List<Integer> atTheSameMoment(ExecutorService executor, List<Callable<Integer>> requests)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> synchronizedRequests = requests.stream()
                .<Callable<Integer>>map(request -> () -> {
                    start.await();
                    return request.call();
                })
                .toList();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> status : executor.invokeAll(synchronizedRequests)) {
            statuses.add(status.get());
        }
        return statuses;
    }

    private long createBook() throws Exception {
        return idOf(post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}"));
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static long idOf(HttpResponse<String> response) {
        assertEquals(201, response.statusCode(), response::body);
        Number id = JsonPath.read(response.body(), "$.id");
        return id.longValue();
    }

}
