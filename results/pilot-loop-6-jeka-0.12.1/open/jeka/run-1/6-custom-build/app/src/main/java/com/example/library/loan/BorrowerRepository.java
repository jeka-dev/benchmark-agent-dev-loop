package com.example.library.loan;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface BorrowerRepository extends Repository<Borrower, String> {

    /** Creates the borrower if needed, and locks its row until the end of the transaction. */
    @Modifying
    @Query(value = "merge into borrower (name_key) key (name_key) values (:nameKey)", nativeQuery = true)
    void createOrLock(String nameKey);

}
