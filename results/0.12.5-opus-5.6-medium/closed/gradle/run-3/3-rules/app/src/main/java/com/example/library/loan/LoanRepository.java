package com.example.library.loan;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row so that concurrent requests cannot return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);

    /** Counts the books a borrower currently has on loan, ignoring the case of the name. */
    @Query("select count(l) from Loan l where l.returned = false and upper(l.borrower) = upper(:borrower)")
    long countActiveByBorrower(String borrower);
}
