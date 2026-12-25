package com.example.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Atomically closes an open loan; returns 0 if it was already returned. */
    @Modifying(clearAutomatically = true)
    @Query("update Loan l set l.returned = true where l.id = :id and l.returned = false")
    int markReturned(Long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
