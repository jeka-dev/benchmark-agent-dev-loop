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
        Book book = givenBook();

        assertThat(bookMapper.toResponse(book)).isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", true));
        assertThat(bookMapper.toResponses(List.of(book))).containsExactly(bookMapper.toResponse(book));
    }

    @Test
    void mapsLoan() {
        Book book = givenBook();
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 42L);

        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(42L, 7L, "Alice", false));
        assertThat(bookMapper.toResponse(book).available()).isFalse();

        loan.giveBack();

        assertThat(loanMapper.toResponse(loan).returned()).isTrue();
    }

    private static Book givenBook() {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L);
        return book;
    }
}
