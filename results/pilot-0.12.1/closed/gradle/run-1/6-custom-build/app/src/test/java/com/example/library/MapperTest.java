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
        Book available = book(7);
        Book onLoan = book(8);
        onLoan.setAvailable(false);

        assertThat(bookMapper.toResponses(List.of(available, onLoan))).containsExactly(
                new BookResponse(7L, "Dune", "Frank Herbert", true),
                new BookResponse(8L, "Dune", "Frank Herbert", false));
    }

    @Test
    void mapsLoanWithTheIdOfItsBook() {
        Loan loan = new Loan(book(7), "Alice");
        ReflectionTestUtils.setField(loan, "id", 42L);
        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(42L, 7L, "Alice", false));

        loan.setReturned(true);
        assertThat(loanMapper.toResponse(loan)).isEqualTo(new LoanResponse(42L, 7L, "Alice", true));
    }

    private static Book book(long id) {
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
