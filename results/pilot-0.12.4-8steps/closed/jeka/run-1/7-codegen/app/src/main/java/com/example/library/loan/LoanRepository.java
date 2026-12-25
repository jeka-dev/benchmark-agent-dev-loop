package com.example.library.loan;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the loan until the end of the transaction, so that it can't be returned twice concurrently. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);

    /** Number of books the borrower currently has on loan. */
    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
