package com.example.library.loan;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row so that concurrent requests cannot both return the same loan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);

    /** Counts the books the borrower currently has, comparing names ignoring case. */
    @Query("select count(l) from Loan l where l.returned = false and lower(l.borrower) = lower(:borrower)")
    long countActiveByBorrower(String borrower);
}
