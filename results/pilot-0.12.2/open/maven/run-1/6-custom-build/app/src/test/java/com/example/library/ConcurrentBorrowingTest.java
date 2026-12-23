package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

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

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Many people borrow the same book at the very same moment, through the real web server. A race does not show every
 * time, hence the repetitions. Uses its own database, since the server does not share the context of the other tests.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrent-borrowing;DB_CLOSE_DELAY=-1")
class ConcurrentBorrowingTest {

    private static final int BORROWERS = 20;
    private static final int REPETITIONS = 50;
    private static final HttpClient CLIENT = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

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

    @AfterAll
    static void close() {
        EXECUTOR.shutdownNow();
        CLIENT.close();
    }

    @RepeatedTest(REPETITIONS)
    void exactlyOneBorrowerGetsTheBook() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();

        List<Integer> statuses = atTheSameMoment(borrowRequests(bookId));

        assertThat(statuses).containsExactlyInAnyOrderElementsOf(oneCreatedAndOtherwiseConflicts());
        assertThat(loans.findAll()).hasSize(1);
        assertThat(books.findById(bookId)).get().extracting(Book::isAvailable).isEqualTo(false);
    }

    @RepeatedTest(REPETITIONS)
    void atMostOneBorrowerGetsTheBookWhileItIsBeingReturned() throws Exception {
        long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
        assertThat(post("/books/" + bookId + "/loans", "{\"borrower\": \"Alice\"}")).isEqualTo(201);
        long loanId = loans.findAll().getFirst().getId();
        List<Callable<Integer>> requests = borrowRequests(bookId);
        requests.add(() -> post("/loans/" + loanId + "/return", ""));

        List<Integer> statuses = atTheSameMoment(requests);

        assertThat(statuses.removeLast()).as("return").isEqualTo(200);
        assertThat(statuses).as("loans").allMatch(status -> status == 201 || status == 409);
        int borrowed = Collections.frequency(statuses, 201);
        assertThat(borrowed).isLessThanOrEqualTo(1);
        assertThat(loans.findAll()).filteredOn(loan -> !loan.isReturned()).hasSize(borrowed);
        assertThat(books.findById(bookId)).get().extracting(Book::isAvailable).isEqualTo(borrowed == 0);
    }

    private static List<Integer> oneCreatedAndOtherwiseConflicts() {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(BORROWERS - 1, 409));
        expected.add(201);
        return expected;
    }

    private List<Callable<Integer>> borrowRequests(long bookId) {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < BORROWERS; i++) {
            String body = "{\"borrower\": \"Borrower %d\"}".formatted(i);
            requests.add(() -> post("/books/" + bookId + "/loans", body));
        }
        return requests;
    }

    /** Returns the statuses in the order of the requests. */
    private List<Integer> atTheSameMoment(List<Callable<Integer>> requests) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(requests.size());
        List<Future<Integer>> results = new ArrayList<>();
        for (Callable<Integer> request : requests) {
            results.add(EXECUTOR.submit(() -> {
                barrier.await();
                return request.call();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        return statuses;
    }

    private int post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return CLIENT.send(request, BodyHandlers.discarding()).statusCode();
    }
}
