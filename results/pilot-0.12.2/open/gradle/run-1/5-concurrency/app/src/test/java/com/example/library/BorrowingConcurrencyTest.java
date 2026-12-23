package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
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
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** Sends real HTTP requests released at the same instant, repeatedly since a race does not show up every time. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        // Not the database of the other tests, whose application may be alive in the same JVM.
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class BorrowingConcurrencyTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 16;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @AfterEach
    void close() {
        executor.close();
        http.close();
    }

    @Test
    void exactlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.addFirst(201);

        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Anon")).getId();

            List<Integer> statuses = simultaneously(borrowAttempts(bookId, round));

            assertThat(statuses).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(1);
        }
    }

    @Test
    void bookBeingReturnedIsNeverLentTwice() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Anon")).getId();
            int loanId = JsonPath.read(borrow(bookId, "First of round " + round).body(), "$.id");
            List<Callable<Integer>> attempts = borrowAttempts(bookId, round);
            attempts.addFirst(() -> post("/loans/" + loanId + "/return", "").statusCode());

            List<Integer> statuses = simultaneously(attempts);

            assertThat(statuses.getFirst()).as("return in round %d", round).isEqualTo(200);
            List<Integer> borrowStatuses = statuses.subList(1, statuses.size());
            // Nobody gets the book if every attempt came before the return.
            long lent = borrowStatuses.stream().filter(status -> status == 201).count();
            assertThat(borrowStatuses).as("round %d", round).containsAnyOf(409).isSubsetOf(201, 409);
            assertThat(lent).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(lent);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(lent == 0);
        }
    }

    /** Different borrowers every time, so that the limit of loans per borrower does not interfere. */
    private List<Callable<Integer>> borrowAttempts(long bookId, int round) {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String borrower = "Borrower %d of round %d".formatted(i, round);
            attempts.add(() -> borrow(bookId, borrower).statusCode());
        }
        return attempts;
    }

    private List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            tasks.add(() -> {
                start.await();
                return request.call();
            });
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : executor.invokeAll(tasks)) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId)
                .filter(loan -> !loan.isReturned())
                .count();
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws IOException, InterruptedException {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
        return http.send(request, BodyHandlers.ofString());
    }
}
