package library;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Locks the row, so that concurrent requests on the same loan are processed one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select loan from Loan loan where loan.id = :id")
    Optional<Loan> findByIdForUpdate(long id);

    long countByBorrowerIgnoreCaseAndReturnedFalse(String borrower);

}
