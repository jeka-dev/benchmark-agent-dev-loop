package com.example.library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Loads the loan with a row lock, so that concurrent state changes are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Loan e where e.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
