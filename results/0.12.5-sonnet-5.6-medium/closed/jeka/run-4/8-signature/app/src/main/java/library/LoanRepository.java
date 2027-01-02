package library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

    /** Atomically closes the loan if it is open. Returns 0 if it is not. */
    @Modifying(clearAutomatically = true)
    @Query("update Loan l set l.returned = true where l.id = :id and l.returned = false")
    int markReturned(Long id);
}
