package org.example.library.loan;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

    /** Locks the row, so that concurrent requests can't return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Loan> findForUpdateById(Long id);
}
