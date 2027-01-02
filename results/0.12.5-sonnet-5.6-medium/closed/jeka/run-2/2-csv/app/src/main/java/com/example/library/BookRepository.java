package com.example.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Atomic: of concurrent calls for the same book, only one gets 1. */
    @Modifying
    @Query("update Book b set b.available = false where b.id = :id and b.available = true")
    int markBorrowed(Long id);

    @Modifying
    @Query("update Book b set b.available = true where b.id = :id")
    void markAvailable(Long id);
}
