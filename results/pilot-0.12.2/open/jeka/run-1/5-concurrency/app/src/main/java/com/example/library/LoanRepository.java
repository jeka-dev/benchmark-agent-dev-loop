package com.example.library;

import org.springframework.data.jpa.repository.JpaRepository;

interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

}
