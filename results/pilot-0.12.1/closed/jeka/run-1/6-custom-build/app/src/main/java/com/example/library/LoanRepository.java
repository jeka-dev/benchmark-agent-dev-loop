package com.example.library;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Public because JeKa runs the tests with another context class loader, from which Spring can't proxy a non-public
 * interface.
 */
public interface LoanRepository extends JpaRepository<Loan, Long> {

    int countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

}
