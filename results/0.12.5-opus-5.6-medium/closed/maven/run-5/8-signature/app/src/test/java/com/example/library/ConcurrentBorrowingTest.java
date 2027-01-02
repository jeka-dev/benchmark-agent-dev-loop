package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends truly simultaneous HTTP requests to a running server, many times over as races are a matter of luck. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class ConcurrentBorrowingTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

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
    void exactlyOneOfSeveralSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.addFirst(201);

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long bookId = books.save(new Book("Book " + round, "Someone")).getId();
                CyclicBarrier start = new CyclicBarrier(BORROWERS);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < BORROWERS; i++) {
                    HttpRequest request = borrowRequest(bookId, "borrower-" + round + "-" + i);
                    requests.add(() -> {
                        start.await();
                        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> response : executor.invokeAll(requests)) {
                    statuses.add(response.get());
                }

                assertThat(statuses).as("statuses in round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            }
        }
    }

    private HttpRequest borrowRequest(long bookId, String borrower) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                .build();
    }
}
