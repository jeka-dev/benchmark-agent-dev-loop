package com.example.library.loan;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /**
     * Atomically closes an open loan, so that it can only be returned once.
     *
     * @return 1 if this call returned the loan, 0 if it was not open
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Loan l set l.returned = true where l.id = :id and l.returned = false")
    int markReturned(Long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
