package com.example.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Atomic: of concurrent calls for the same loan, only one gets 1. */
    @Modifying
    @Query("update Loan l set l.returned = true where l.id = :id and l.returned = false")
    int markReturned(Long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
