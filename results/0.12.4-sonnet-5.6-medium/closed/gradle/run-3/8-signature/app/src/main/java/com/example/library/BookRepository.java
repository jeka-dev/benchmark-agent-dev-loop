package com.example.library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Atomically claims an available book. Returns 0 if it is missing or already on loan. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Book b set b.available = false where b.id = :id and b.available = true")
    int markBorrowed(Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Book b set b.available = true where b.id = :id")
    int markAvailable(Long id);
}
