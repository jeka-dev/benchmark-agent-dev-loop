package com.example.library.book;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Long> {

    /**
     * Atomically takes an available book off the shelf, so that concurrent requests cannot both borrow it.
     *
     * @return 1 if this call claimed the book, 0 if it was not available
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Book b set b.available = false where b.id = :id and b.available = true")
    int markBorrowed(Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Book b set b.available = true where b.id = :id")
    int markAvailable(Long id);
}
