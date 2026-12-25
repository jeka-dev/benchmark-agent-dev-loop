package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class MapperTest {

    private final Book book = new Book("Dune", "Frank Herbert");

    MapperTest() {
        ReflectionTestUtils.setField(book, "id", 7L);
    }

    @Test
    void mapsBook() {
        assertThat(Mappers.getMapper(BookMapper.class).toDto(book))
                .isEqualTo(new BookDto(7L, "Dune", "Frank Herbert", true));
    }

    @Test
    void mapsLoan() {
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 42L);
        LoanMapper mapper = Mappers.getMapper(LoanMapper.class);

        assertThat(mapper.toDto(loan)).isEqualTo(new LoanDto(42L, 7L, "Alice", false));

        loan.markReturned();
        assertThat(mapper.toDto(loan)).isEqualTo(new LoanDto(42L, 7L, "Alice", true));
    }
}
