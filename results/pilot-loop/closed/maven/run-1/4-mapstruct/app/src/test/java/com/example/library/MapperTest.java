package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookMapper;
import com.example.library.book.BookResponse;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanMapper;
import com.example.library.loan.LoanResponse;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class MapperTest {

    @Test
    void mapsBook() {
        assertThat(Mappers.getMapper(BookMapper.class).toResponse(book()))
                .isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", false));
    }

    @Test
    void mapsLoan() {
        Loan loan = new Loan(book(), "Alice");
        loan.setReturned(true);
        ReflectionTestUtils.setField(loan, "id", 42L);

        assertThat(Mappers.getMapper(LoanMapper.class).toResponse(loan))
                .isEqualTo(new LoanResponse(42L, 7L, "Alice", true));
    }

    private static Book book() {
        Book book = new Book("Dune", "Frank Herbert");
        book.setAvailable(false);
        ReflectionTestUtils.setField(book, "id", 7L);
        return book;
    }
}
