package com.example.library.loan;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

/**
 * Serializes the loans of a given borrower, so that simultaneous requests for different
 * books cannot exceed the loan limit. In-process locks are enough because the database
 * is in memory, hence never shared with another instance of the application.
 */
@Component
class BorrowerLocks {

    /** A fixed number of locks, each shared by several borrowers, keeps memory bounded. */
    private final Lock[] locks = Stream.generate(ReentrantLock::new).limit(64).toArray(Lock[]::new);

    <T> T withLock(String borrowerKey, Supplier<T> action) {
        Lock lock = locks[Math.floorMod(borrowerKey.hashCode(), locks.length)];
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
