package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.book.Book;
import com.example.library.book.BookMapper;
import com.example.library.book.BookResponse;
import com.example.library.loan.Loan;
import com.example.library.loan.LoanMapper;
import com.example.library.loan.LoanResponse;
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

        assertThat(bookMapper.toResponse(book)).isEqualTo(new BookResponse(7L, "Dune", "Herbert", true));
        assertThat(bookMapper.toResponses(List.of(book)))
                .containsExactly(new BookResponse(7L, "Dune", "Herbert", true));
    }

    @Test
    void mapsLoanWithIdOfItsBook() {
        Book book = book(7);
        Loan loan = new Loan(book, "Alice");
        ReflectionTestUtils.setField(loan, "id", 3L);

        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(3L, 7L, "Alice", false));
        assertThat(bookMapper.toResponse(book).available()).isFalse();
    }

    private static Book book(long id) {
        Book book = new Book("Dune", "Herbert");
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
