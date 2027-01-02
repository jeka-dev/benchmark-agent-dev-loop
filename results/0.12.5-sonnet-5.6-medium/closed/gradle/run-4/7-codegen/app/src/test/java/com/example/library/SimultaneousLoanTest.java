package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Many people borrowing one book at the same moment, over real HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SimultaneousLoanTest {

    private static final int ROUNDS = 25;
    private static final int PEOPLE = 40;

    @LocalServerPort
    int port;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exactlyOnePersonGetsTheBook() throws Exception {
        try (var executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 0; round < ROUNDS; round++) {
                long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
                var start = new CyclicBarrier(PEOPLE);
                var requests = new ArrayList<Callable<Integer>>();
                for (int person = 0; person < PEOPLE; person++) {
                    // A different borrower each time, so the three-loan limit plays no part.
                    String borrower = "reader-" + round + "-" + person;
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return borrow(bookId, borrower);
                    });
                }

                var statuses = executor.invokeAll(requests).stream().map(f -> f.resultNow()).toList();

                var expected = new ArrayList<>(Collections.nCopies(PEOPLE - 1, 409));
                expected.add(201);
                assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round + 1);
            }
        }
    }

    private int borrow(long bookId, String borrower) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\":\"" + borrower + "\"}"))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
