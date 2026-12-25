package com.example.library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Locks the row until the transaction ends, so concurrent state changes are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Book> findForUpdateById(Long id);
}
