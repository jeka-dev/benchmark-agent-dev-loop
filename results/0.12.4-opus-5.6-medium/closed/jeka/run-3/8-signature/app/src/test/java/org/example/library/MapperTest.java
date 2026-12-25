package org.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class MapperTest {

    private final BookMapper bookMapper = Mappers.getMapper(BookMapper.class);
    private final LoanMapper loanMapper = Mappers.getMapper(LoanMapper.class);

    @Test
    void mapsBooks() {
        Book book = book(7);

        assertThat(bookMapper.toDto(book)).isEqualTo(new BookDto(7L, "Dune", "Herbert", true));
        assertThat(bookMapper.toDtos(List.of(book))).containsExactly(new BookDto(7L, "Dune", "Herbert", true));
    }

    @Test
    void mapsLoan() {
        Book book = book(7);
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 3L);

        assertThat(loanMapper.toDto(loan)).isEqualTo(new LoanDto(3L, 7L, "Alice", false));
        assertThat(bookMapper.toDto(book).available()).isFalse();

        loan.giveBack();
        assertThat(loanMapper.toDto(loan).returned()).isTrue();
    }

    private static Book book(long id) {
        Book book = new Book("Dune", "Herbert");
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
