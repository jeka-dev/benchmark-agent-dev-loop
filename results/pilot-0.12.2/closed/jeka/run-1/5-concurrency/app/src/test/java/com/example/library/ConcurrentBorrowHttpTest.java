package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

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

import static org.assertj.core.api.Assertions.assertThat;

/** Borrows the same book at the same moment, with real HTTP requests handled by the threads of the server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowHttpTest {

    /** More than the 10 connections of the database pool. */
    private static final int BORROWERS = 20;

    /** A race doesn't show up each time: try with several books. */
    private static final int ROUNDS = 30;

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
    void sameBookBorrowedAtTheSameMoment_oneGets201AndTheOthers409() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.addFirst(201);

        try (HttpClient client = HttpClient.newHttpClient();
             ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long bookId = books.save(new Book("Book " + round, "Someone")).getId();

                List<Integer> statuses = borrowAtTheSameMoment(client, executor, bookId, round);

                assertThat(statuses).as("statuses of round %d", round).containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
            }
        }
    }

    private List<Integer> borrowAtTheSameMoment(HttpClient client, ExecutorService executor, long bookId, int round)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            // Distinct borrowers, so that the limit of loans per borrower plays no role
            String borrower = "Borrower " + round + "-" + i;
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"borrower\": \"" + borrower + "\"}"))
                    .build();
            requests.add(() -> {
                start.await();
                return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : executor.invokeAll(requests)) {
            statuses.add(response.get());
        }
        return statuses;
    }

}
