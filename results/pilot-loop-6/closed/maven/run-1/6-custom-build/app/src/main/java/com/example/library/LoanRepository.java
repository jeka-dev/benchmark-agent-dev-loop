package com.example.library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row so that concurrent requests cannot both return the same loan. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);

    /** Counts the books a borrower currently has, ignoring the case of the name. */
    @Query("""
            select count(l) from Loan l
            where l.returned = false and lower(cast(l.borrower as string)) = lower(:borrower)""")
    long countCurrentLoans(String borrower);
}
