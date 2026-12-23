package com.example.library.book;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class BookMapperTest {

    private final BookMapper mapper = Mappers.getMapper(BookMapper.class);

    @Test
    void mapsEveryField() {
        Book available = book(1L, "Dune", "Frank Herbert");
        Book onLoan = book(2L, "Emma", "Jane Austen");
        onLoan.setAvailable(false);

        assertThat(mapper.toResponse(available)).isEqualTo(new BookResponse(1L, "Dune", "Frank Herbert", true));
        assertThat(mapper.toResponses(List.of(onLoan, available))).containsExactly(
                new BookResponse(2L, "Emma", "Jane Austen", false),
                new BookResponse(1L, "Dune", "Frank Herbert", true));
    }

    private static Book book(Long id, String title, String author) {
        Book book = new Book(title, author);
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
