package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class MapperTests {

    private final BookMapper bookMapper = Mappers.getMapper(BookMapper.class);
    private final LoanMapper loanMapper = Mappers.getMapper(LoanMapper.class);

    @Test
    void mapsBook() {
        assertThat(bookMapper.toResponse(book())).isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", true));
    }

    @Test
    void mapsLoanWithTheIdOfItsBook() {
        Loan loan = new Loan(book(), "Alice");
        ReflectionTestUtils.setField(loan, "id", 3L);

        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(3L, 7L, "Alice", false));
        loan.markReturned();
        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(3L, 7L, "Alice", true));
    }

    private static Book book() {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L);
        return book;
    }
}
