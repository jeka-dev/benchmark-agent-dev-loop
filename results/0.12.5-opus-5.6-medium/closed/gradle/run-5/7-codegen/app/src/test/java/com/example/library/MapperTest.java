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
        Book dune = book(7, "Dune", "Frank Herbert");
        Book emma = book(8, "Emma", "Jane Austen");
        emma.setAvailable(false);

        assertThat(bookMapper.toResponses(List.of(dune, emma))).containsExactly(
                new BookResponse(7L, "Dune", "Frank Herbert", true),
                new BookResponse(8L, "Emma", "Jane Austen", false));
    }

    @Test
    void mapsLoanWithTheIdOfItsBook() {
        Loan loan = new Loan(book(7, "Dune", "Frank Herbert"), "Alice");
        ReflectionTestUtils.setField(loan, "id", 3L);
        loan.setReturned(true);

        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(3L, 7L, "Alice", true));
    }

    private static Book book(long id, String title, String author) {
        Book book = new Book(title, author);
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
