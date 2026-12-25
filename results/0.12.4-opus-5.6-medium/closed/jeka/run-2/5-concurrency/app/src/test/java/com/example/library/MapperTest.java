package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class MapperTest {

    @Test
    void mapsBook() {
        assertThat(Mappers.getMapper(BookMapper.class).toResponse(borrowedBook()))
                .isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", false));
    }

    @Test
    void mapsLoan() {
        Loan loan = new Loan(borrowedBook(), "Alice");
        ReflectionTestUtils.setField(loan, "id", 3L);
        loan.setReturned(true);

        assertThat(Mappers.getMapper(LoanMapper.class).toResponse(loan))
                .isEqualTo(new LoanResponse(3L, 7L, "Alice", true));
    }

    private static Book borrowedBook() {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L);
        book.setAvailable(false);
        return book;
    }
}
