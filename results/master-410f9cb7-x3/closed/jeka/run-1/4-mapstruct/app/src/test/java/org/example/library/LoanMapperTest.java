package org.example.library;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class LoanMapperTest {

    private final LoanMapper mapper = Mappers.getMapper(LoanMapper.class);

    @Test
    void mapsLoan() {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L); // normally set by JPA
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 42L);

        assertThat(mapper.toDto(loan)).isEqualTo(new LoanDto(42, 7, "Alice", false));

        loan.giveBack();
        assertThat(mapper.toDto(loan)).isEqualTo(new LoanDto(42, 7, "Alice", true));
    }

}
