package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.Loan;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Sends truly simultaneous requests to a real server, many times since a race only shows up sometimes. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:concurrency")
class BorrowConcurrencyTest {

    private static final int ROUNDS = 50;
    private static final int CLIENTS = 16;

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(CLIENTS);

    @AfterEach
    void close() {
        executor.shutdownNow();
        http.close();
    }

    @Test
    void onlyOneOfSeveralPeopleBorrowsTheBook() throws Exception {
        List<Integer> expected = new ArrayList<>(Collections.nCopies(CLIENTS - 1, 409));
        expected.addFirst(201);

        for (int round = 0; round < ROUNDS; round++) {
            long bookId = books.save(new Book("Dune", "Frank Herbert")).getId();
            List<HttpRequest> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                requests.add(borrow(bookId, "round" + round + "-person" + i));
            }

            assertThat(sendAtOnce(requests)).as("round %d", round).containsExactlyInAnyOrderElementsOf(expected);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(1);
        }
    }

    @Test
    void borrowingWhileTheBookIsBeingReturnedStaysConsistent() throws Exception {
        int returns = 4;

        for (int round = 0; round < ROUNDS; round++) {
            Book book = new Book("Dune", "Frank Herbert");
            book.setAvailable(false);
            long bookId = books.save(book).getId();
            long loanId = loans.save(new Loan(book, "round" + round + "-first")).getId();
            List<HttpRequest> requests = new ArrayList<>();
            for (int i = 0; i < CLIENTS; i++) {
                requests.add(i < returns
                        ? post("/loans/" + loanId + "/return", "")
                        : borrow(bookId, "round" + round + "-person" + i));
            }

            List<Integer> statuses = sendAtOnce(requests);

            assertThat(statuses.subList(0, returns)).as("returns, round %d", round)
                    .containsExactlyInAnyOrder(200, 409, 409, 409);
            List<Integer> borrows = statuses.subList(returns, CLIENTS);
            long borrowed = borrows.stream().filter(status -> status == 201).count();
            assertThat(borrows).as("borrows, round %d", round).containsAnyOf(201, 409).isSubsetOf(201, 409);
            // Zero if every borrower came before the return.
            assertThat(borrowed).as("round %d", round).isLessThanOrEqualTo(1);
            assertThat(activeLoans(bookId)).as("round %d", round).isEqualTo(borrowed);
            assertThat(books.findById(bookId).orElseThrow().isAvailable()).isEqualTo(borrowed == 0);
        }
    }

    /** Returns the statuses in the order of the requests. */
    private List<Integer> sendAtOnce(List<HttpRequest> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<Integer>> responses = new ArrayList<>();
        for (HttpRequest request : requests) {
            responses.add(executor.submit(() -> {
                start.await();
                return http.send(request, BodyHandlers.discarding()).statusCode();
            }));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> response : responses) {
            statuses.add(response.get());
        }
        return statuses;
    }

    private long activeLoans(long bookId) {
        return loans.findAll().stream()
                .filter(loan -> loan.getBook().getId() == bookId && !loan.isReturned())
                .count();
    }

    private HttpRequest borrow(long bookId, String borrower) {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"%s\"}".formatted(borrower));
    }

    private HttpRequest post(String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
    }
}
