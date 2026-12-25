package com.example.library;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Loads the book with a row lock, so that concurrent state changes are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Book e where e.id = :id")
    Optional<Book> findByIdForUpdate(Long id);
}
