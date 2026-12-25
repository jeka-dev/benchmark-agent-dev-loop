package com.example.library.loan;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Loads a loan holding a row lock, so that it cannot be returned twice concurrently. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Loan> findForUpdateById(Long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
