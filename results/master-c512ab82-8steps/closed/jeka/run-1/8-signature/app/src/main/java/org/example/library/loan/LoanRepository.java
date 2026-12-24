package org.example.library.loan;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Counts the books a borrower has on loan. */
    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);
}
