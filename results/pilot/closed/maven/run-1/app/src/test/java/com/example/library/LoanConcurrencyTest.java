package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.BookRequest;
import com.example.library.book.BookService;
import com.example.library.error.ConflictException;
import com.example.library.loan.LoanRequest;
import com.example.library.loan.LoanService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LoanConcurrencyTest {

    private static final int THREADS = 8;

    @Autowired
    private BookService bookService;

    @Autowired
    private LoanService loanService;

    @Test
    void onlyOneConcurrentBorrowerAndReturnSucceeds() throws Exception {
        for (int round = 0; round < 10; round++) {
            Long bookId = bookService.create(new BookRequest("Dune", "Frank Herbert")).id();

            List<Long> loanIds = successesOf(() -> loanService.borrow(bookId, new LoanRequest("Alice")).id());
            assertThat(loanIds).hasSize(1);
            assertThat(bookService.findById(bookId).available()).isFalse();

            assertThat(successesOf(() -> loanService.returnLoan(loanIds.getFirst()).id())).hasSize(1);
            assertThat(bookService.findById(bookId).available()).isTrue();
        }
    }

    /** Runs the action on all threads at once; conflicts are expected, any other failure is rethrown. */
    private static <T> List<T> successesOf(Callable<T> action) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<T> successes = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<T>> futures = new ArrayList<>();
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
            for (Future<T> future : futures) {
                T result = future.get();
                if (result != null) {
                    successes.add(result);
                }
            }
        }
        return successes;
    }
}
