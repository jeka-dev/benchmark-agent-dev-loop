package com.example.library.loan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.util.Locale;

/** A person who borrowed books. Its row is the lock that serializes the loans of a same borrower. */
@Entity
public class Borrower {

    /** Changing the case of a character gives at most 3 characters. */
    static final int KEY_LENGTH = 3 * 255;

    @Id
    @Column(name = "name_key", length = KEY_LENGTH)
    private String nameKey;

    protected Borrower() {
        // for JPA
    }

    /** Returns the same key for names that differ only by case. */
    static String keyOf(String name) {
        // Upper case first, as some characters only match in upper case, e.g. the two lower case sigmas
        return name.toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
    }

}
