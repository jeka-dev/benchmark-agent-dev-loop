package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends simultaneous requests to the real server, over many rounds since a race does not show up every time. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-loans;DB_CLOSE_DELAY=-1")
class ConcurrentLoanTest {

    private static final int ROUNDS = 50;
    private static final int BORROWERS = 20;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(BORROWERS + 1);

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @AfterEach
    void close() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void exactlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        List<Integer> oneCreatedOthersConflict = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        oneCreatedOthersConflict.addFirst(201);

        for (int round = 1; round <= ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();

            List<Integer> statuses = simultaneously(borrowRequests(bookId, round));

            assertThat(statuses.stream().sorted().toList())
                    .as("statuses of round %d", round)
                    .isEqualTo(oneCreatedOthersConflict);
            assertThat(loans.count()).as("loans after round %d", round).isEqualTo(round);
        }
    }

    @Test
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        for (int round = 1; round <= ROUNDS; round++) {
            long bookId = books.save(new Book("Book " + round, "Author")).getId();
            HttpResponse<String> firstLoan = borrow(bookId, "First borrower " + round);
            assertThat(firstLoan.statusCode()).isEqualTo(201);
            long loanId = JsonPath.<Number>read(firstLoan.body(), "$.id").longValue();

            List<Callable<Integer>> requests = borrowRequests(bookId, round);
            requests.addFirst(() -> post("/loans/" + loanId + "/return", "").statusCode());
            List<Integer> statuses = simultaneously(requests);

            assertThat(statuses.getFirst()).as("return in round %d", round).isEqualTo(200);
            List<Integer> borrowStatuses = statuses.subList(1, statuses.size());
            assertThat(borrowStatuses).as("statuses of round %d", round).isSubsetOf(201, 409);
            assertThat(Collections.frequency(borrowStatuses, 201)).as("loans in round %d", round).isLessThanOrEqualTo(1);
            long activeLoans = loans.findAll().stream().filter(loan -> !loan.isReturned()).count();
            assertThat(activeLoans).isEqualTo(Collections.frequency(borrowStatuses, 201));
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(activeLoans == 0);
            emptyLibrary();
        }
    }

    private List<Callable<Integer>> borrowRequests(long bookId, int round) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 1; i <= BORROWERS; i++) {
            // Different people, so that the limit of loans per borrower plays no part
            String borrower = "Borrower " + round + "-" + i;
            requests.add(() -> borrow(bookId, borrower).statusCode());
        }
        return requests;
    }

    private HttpResponse<String> borrow(long bookId, String borrower) throws Exception {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build(), BodyHandlers.ofString());
    }

    /** Returns the results in the order of the requests, which all start together. */
    private List<Integer> simultaneously(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            futures.add(executor.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<Integer> results = new ArrayList<>();
        for (Future<Integer> future : futures) {
            results.add(future.get());
        }
        return results;
    }
}
