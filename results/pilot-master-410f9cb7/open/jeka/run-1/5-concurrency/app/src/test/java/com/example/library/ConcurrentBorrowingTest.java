package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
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

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Borrows the same book many times at once, through the real HTTP server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing") // not shared with the other tests
class ConcurrentBorrowingTest {

    /** A race may not show at the first attempt. */
    private static final int ROUNDS = 30;

    private static final int BORROWERS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private LibraryService library;

    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        long book = library.addBook(new BookRequest("Dune", "Frank Herbert")).id();
        List<Integer> expectedStatuses = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expectedStatuses.addFirst(201);

        try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                List<HttpResponse<String>> responses = borrowAtOnce(client, executor, book);

                assertThat(responses).as("round %d", round)
                        .extracting(HttpResponse::statusCode)
                        .containsExactlyInAnyOrderElementsOf(expectedStatuses);
                assertThat(loans.count()).isEqualTo(round);
                assertThat(library.getBook(book).available()).isFalse();

                String loan = responses.stream()
                        .filter(response -> response.statusCode() == 201)
                        .findFirst().orElseThrow().body();
                library.returnLoan(JsonPath.<Number>read(loan, "$.id").longValue());
            }
        }
    }

    private List<HttpResponse<String>> borrowAtOnce(HttpClient client, ExecutorService executor, long book)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Future<HttpResponse<String>>> futures = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String borrower = "Borrower " + i;
            futures.add(executor.submit(() -> {
                start.await();
                return borrow(client, book, borrower);
            }));
        }
        List<HttpResponse<String>> responses = new ArrayList<>();
        for (Future<HttpResponse<String>> future : futures) {
            responses.add(future.get());
        }
        return responses;
    }

    private HttpResponse<String> borrow(HttpClient client, long book, String borrower)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:%d/books/%d/loans".formatted(port, book)))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"borrower\": \"%s\"}".formatted(borrower)))
                .build();
        return client.send(request, BodyHandlers.ofString());
    }

}
