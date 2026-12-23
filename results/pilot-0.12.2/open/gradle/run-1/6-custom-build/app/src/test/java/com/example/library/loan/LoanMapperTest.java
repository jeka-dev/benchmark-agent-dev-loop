package com.example.library.loan;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class LoanMapperTest {

    private final LoanMapper mapper = Mappers.getMapper(LoanMapper.class);

    @Test
    void mapsLoanWithTheIdOfItsBook() {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L);
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 42L);
        loan.setReturned(true);

        assertThat(mapper.toResponse(loan)).isEqualTo(new LoanResponse(42L, 7L, "Alice", true));
    }
}
