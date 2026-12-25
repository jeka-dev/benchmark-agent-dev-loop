package com.example.library.book;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Loads a book holding a row lock, so that concurrent borrowers are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Book> findForUpdateById(Long id);
}
