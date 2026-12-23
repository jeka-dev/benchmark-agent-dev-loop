package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Several people borrow the same book at the very same moment, through the real HTTP server. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConcurrentBorrowTest {

    private static final int PEOPLE = 16;
    /** A race does not show up every time, so it is run on many books. */
    private static final int ROUNDS = 50;

    @Value("${local.server.port}")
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
        List<Integer> expected = new ArrayList<>(Collections.nCopies(PEOPLE - 1, 409));
        expected.addFirst(201);

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(PEOPLE)) {
            for (int round = 1; round <= ROUNDS; round++) {
                long bookId = books.save(new Book("Book " + round, "Author")).getId();

                assertThat(borrowTogether(client, executor, bookId, round))
                        .as("statuses of round %d", round)
                        .containsExactlyInAnyOrderElementsOf(expected);
                assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
                assertThat(books.findById(bookId).orElseThrow().isAvailable()).isFalse();
            }
        }
    }

    private List<Integer> borrowTogether(HttpClient client, ExecutorService executor, long bookId, int round)
            throws Exception {
        CyclicBarrier start = new CyclicBarrier(PEOPLE);
        List<Future<Integer>> responses = new ArrayList<>();
        for (int person = 1; person <= PEOPLE; person++) {
            // A new name each time, so that the limit of loans per borrower never plays a part
            HttpRequest request = HttpRequest
                    .newBuilder(URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                    .header("Content-Type", "application/json")
                    .POST(BodyPublishers.ofString("{\"borrower\": \"Person %d-%d\"}".formatted(round, person)))
                    .build();
            responses.add(executor.submit(() -> {
                start.await();
                return client.send(request, BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
    }
}
