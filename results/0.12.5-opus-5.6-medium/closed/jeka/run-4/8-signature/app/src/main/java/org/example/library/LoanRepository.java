package org.example.library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row, so that concurrent requests cannot return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Loan> findForUpdateById(Long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
