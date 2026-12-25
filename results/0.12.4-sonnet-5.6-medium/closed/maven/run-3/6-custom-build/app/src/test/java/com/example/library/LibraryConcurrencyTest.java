package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class LibraryConcurrencyTest {

    private static final int THREADS = 8;

    @Autowired
    LibraryService library;

    @Test
    void onlyOneConcurrentBorrowAndReturnSucceeds() throws Exception {
        for (int round = 0; round < 20; round++) {
            Long bookId = library.addBook("Dune", "Herbert").getId();

            List<Long> loanIds = race(() -> library.borrow(bookId, "Ann").getId());
            assertThat(loanIds).hasSize(1);

            assertThat(race(() -> library.returnLoan(loanIds.getFirst()).getId())).hasSize(1);
        }
    }

    @Test
    void concurrentLoansCannotExceedTheBorrowerLimit() throws Exception {
        for (int round = 0; round < 20; round++) {
            String borrower = "reader-" + round;
            Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
            for (int i = 0; i < THREADS; i++) {
                bookIds.add(library.addBook("Dune", "Herbert").getId());
            }

            assertThat(race(() -> library.borrow(bookIds.remove(), borrower).getId())).hasSize(3);
        }
    }

    /** Runs the action on several threads at once and returns the results of the successful calls. */
    private static <T> List<T> race(Callable<T> action) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(THREADS)) {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    try {
                        return action.call();
                    } catch (ResponseStatusException conflict) {
                        assertThat(conflict.getStatusCode().value()).isEqualTo(409);
                        return null;
                    }
                }));
            }
            start.countDown();
            List<T> successes = new ArrayList<>();
            for (Future<T> future : futures) {
                T result = future.get();
                if (result != null) {
                    successes.add(result);
                }
            }
            return successes;
        }
    }
}
