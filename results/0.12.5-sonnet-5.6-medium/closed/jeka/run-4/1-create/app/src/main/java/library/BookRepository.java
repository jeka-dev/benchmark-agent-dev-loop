package library;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BookRepository extends JpaRepository<Book, Long> {

    /** Atomically takes the book if it is available. Returns 0 if it is not. */
    @Modifying(clearAutomatically = true)
    @Query("update Book b set b.available = false where b.id = :id and b.available = true")
    int markBorrowed(Long id);

    @Modifying(clearAutomatically = true)
    @Query("update Book b set b.available = true where b.id = :id")
    void markAvailable(Long id);
}
