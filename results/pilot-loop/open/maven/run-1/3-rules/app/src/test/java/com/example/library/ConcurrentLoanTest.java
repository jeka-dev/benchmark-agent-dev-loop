package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.BookRequest;
import com.example.library.book.BookService;
import com.example.library.error.ConflictException;
import com.example.library.loan.LoanRequest;
import com.example.library.loan.LoanService;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class ConcurrentLoanTest {

    private static final int THREADS = 8;

    @Autowired
    private BookService bookService;

    @Autowired
    private LoanService loanService;

    @Test
    void onlyOneConcurrentBorrowAndReturnSucceeds() throws Exception {
        Long bookId = bookService.create(new BookRequest("Dune", "Frank Herbert")).id();

        List<Long> loanIds = runConcurrently(() -> loanService.borrow(bookId, new LoanRequest("Alice")).id());
        assertThat(loanIds).hasSize(1);

        Long loanId = loanIds.getFirst();
        assertThat(runConcurrently(() -> loanService.returnLoan(loanId).id())).containsExactly(loanId);
        assertThat(bookService.findById(bookId).available()).isTrue();
    }

    @Test
    void concurrentBorrowsOfDifferentBooksCannotExceedBorrowerLimit() throws Exception {
        Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < THREADS; i++) {
            bookIds.add(bookService.create(new BookRequest("Dune", "Frank Herbert")).id());
        }

        assertThat(runConcurrently(() -> loanService.borrow(bookIds.remove(), new LoanRequest("Bob")).id()))
                .hasSize(3);
    }

    /** Runs the action on all threads at once; returns the successful results and ignores conflicts only. */
    private static List<Long> runConcurrently(Callable<Long> action) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            for (int i = 0; i < THREADS; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    try {
                        return action.call();
                    } catch (ConflictException e) {
                        return null;
                    }
                }));
            }
            start.countDown();
        }
        List<Long> successes = new ArrayList<>();
        for (Future<Long> future : futures) {
            Long result = future.get();
            if (result != null) {
                successes.add(result);
            }
        }
        return successes;
    }
}
