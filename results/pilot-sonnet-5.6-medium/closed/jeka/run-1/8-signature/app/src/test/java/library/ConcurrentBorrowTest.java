package library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing the same book at the same moment, through the real HTTP server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int PEOPLE = 32;
    private static final int ROUNDS = 50;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE, 409));
        expected.set(0, 201);

        try (var client = HttpClient.newHttpClient(); var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                var uri = URI.create("http://localhost:" + port + "/books/" + bookId + "/loans");
                var barrier = new CyclicBarrier(PEOPLE);
                int currentRound = round;
                List<Callable<Integer>> attempts = IntStream.range(0, PEOPLE).<Callable<Integer>>mapToObj(person -> () -> {
                    // A new name each time, so that the limit per borrower plays no part
                    var request = HttpRequest.newBuilder(uri)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"borrower\":\"person-" + currentRound + "-" + person + "\"}"))
                            .build();
                    barrier.await();
                    return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                }).toList();

                var statuses = executor.invokeAll(attempts).stream().map(future -> future.resultNow()).toList();

                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).isEqualTo(round + 1);
            }
        }
    }
}
