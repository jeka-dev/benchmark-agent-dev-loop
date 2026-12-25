package org.example.library;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row until the end of the transaction, so that a loan can't be returned twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findForUpdate(Long id);

    /** Number of books a borrower currently has on loan. */
    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
