package com.example.library.loan;

import com.example.library.book.Book;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class LoanMapperTest {

    private final LoanMapper mapper = Mappers.getMapper(LoanMapper.class);

    @Test
    void mapsLoan() {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L);
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 3L);

        assertThat(mapper.toResponse(loan)).isEqualTo(new LoanResponse(3L, 7L, "Alice", false));

        loan.close();

        assertThat(mapper.toResponse(loan)).isEqualTo(new LoanResponse(3L, 7L, "Alice", true));
    }

}
