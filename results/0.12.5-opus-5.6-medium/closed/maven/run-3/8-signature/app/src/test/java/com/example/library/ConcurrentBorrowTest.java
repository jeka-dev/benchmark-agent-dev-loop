package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends simultaneous requests to a real server. Uses its own database, apart from the other tests. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrow;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowTest {

    private static final int ROUNDS = 100;
    private static final int BORROWERS = 16;

    @LocalServerPort
    private int port;
    @Autowired
    private BookRepository books;
    @Autowired
    private LoanRepository loans;

    @Test
    void exactlyOneOfSeveralSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(List.of(201));
        expected.addAll(Collections.nCopies(BORROWERS - 1, 409));
        List<List<Integer>> wrongRounds = new ArrayList<>();

        try (HttpClient client = HttpClient.newHttpClient();
                ExecutorService executor = Executors.newFixedThreadPool(BORROWERS)) {
            for (int round = 0; round < ROUNDS; round++) {
                List<Integer> statuses = borrowSimultaneously(client, executor, round);
                if (!statuses.equals(expected)) {
                    wrongRounds.add(statuses);
                }
            }
        }

        assertThat(wrongRounds).as("rounds without exactly one 201 and otherwise 409").isEmpty();
        assertThat(loans.count()).isEqualTo(ROUNDS);
    }

    /** Everyone asks for the same new book at once; returns the sorted status codes. */
    private List<Integer> borrowSimultaneously(HttpClient client, ExecutorService executor, int round)
            throws Exception {
        long bookId = books.save(new Book("Book " + round, "Some Author")).getId();
        CyclicBarrier start = new CyclicBarrier(BORROWERS);
        // Names differ in each round, so that the limit of loans per borrower plays no part
        List<Callable<Integer>> requests = IntStream.range(0, BORROWERS)
                .mapToObj(i -> (Callable<Integer>) () -> {
                    HttpRequest request = HttpRequest.newBuilder(
                                    URI.create("http://localhost:" + port + "/books/" + bookId + "/loans"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"borrower\": \"Borrower " + round + "-" + i + "\"}"))
                            .build();
                    start.await();
                    return client.send(request, BodyHandlers.discarding()).statusCode();
                })
                .toList();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> status : executor.invokeAll(requests)) {
            statuses.add(status.get());
        }
        Collections.sort(statuses);
        return statuses;
    }
}
