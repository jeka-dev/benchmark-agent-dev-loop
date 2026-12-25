package com.example.library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Counts the books that the borrower has on loan. The case of the name is ignored. */
    @Query("select count(l) from Loan l where l.returned = false and upper(l.borrower) = upper(:borrower)")
    long countActiveByBorrower(String borrower);

    /** Locks the row, so that concurrent requests can't return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);
}
