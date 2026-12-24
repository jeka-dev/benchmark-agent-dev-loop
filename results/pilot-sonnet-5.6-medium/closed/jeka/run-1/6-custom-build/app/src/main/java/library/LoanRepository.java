package library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface LoanRepository extends JpaRepository<Loan, Long> {

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

    /** Locks the row until the end of the transaction, so that a loan can't be returned twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Loan l where l.id = :id")
    Optional<Loan> findByIdForUpdate(Long id);
}
