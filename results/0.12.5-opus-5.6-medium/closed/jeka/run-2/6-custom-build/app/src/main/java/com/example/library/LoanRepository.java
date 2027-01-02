package com.example.library;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row until the end of the transaction, so that concurrent requests are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select loan from Loan loan where loan.id = :id")
    Optional<Loan> findByIdForUpdate(long id);

    long countByReturnedFalseAndBorrowerIgnoreCase(String borrower);
}
