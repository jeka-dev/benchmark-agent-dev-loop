package com.example.library;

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
        Book dune = book(1, "Dune", "Frank Herbert");
        Book emma = book(2, "Emma", "Jane Austen");
        emma.setAvailable(false);

        assertThat(bookMapper.toResponse(dune)).isEqualTo(new BookResponse(1L, "Dune", "Frank Herbert", true));
        assertThat(bookMapper.toResponses(List.of(dune, emma))).containsExactly(
                new BookResponse(1L, "Dune", "Frank Herbert", true),
                new BookResponse(2L, "Emma", "Jane Austen", false));
    }

    @Test
    void mapsLoan() {
        Loan loan = new Loan(book(1, "Dune", "Frank Herbert"), "Alice");
        ReflectionTestUtils.setField(loan, "id", 7L);

        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(7L, 1L, "Alice", false));

        loan.markReturned();
        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(7L, 1L, "Alice", true));
    }

    private static Book book(long id, String title, String author) {
        Book book = new Book(title, author);
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
