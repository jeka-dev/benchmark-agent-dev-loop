package library;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Number of books the borrower has on loan. */
    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

    /** Locks the row, so that concurrent requests cannot return the same loan twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Loan> findForUpdateById(Long id);

}
