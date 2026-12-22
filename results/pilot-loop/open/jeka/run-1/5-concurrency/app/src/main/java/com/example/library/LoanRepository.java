package com.example.library;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row, so that concurrent requests cannot return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);

    /** Counts the books a borrower has on loan. Names are compared ignoring case. */
    @Query("select count(l) from Loan l where l.returned = false and lower(l.borrower) = lower(:borrower)")
    long countCurrentLoans(String borrower);

}
