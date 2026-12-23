package library;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Locks the row, so that concurrent requests cannot borrow the same book twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Book> findForUpdateById(Long id);

}
