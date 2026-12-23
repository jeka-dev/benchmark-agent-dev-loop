package com.example.library.book;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class BookMapperTest {

    private final BookMapper mapper = Mappers.getMapper(BookMapper.class);

    @Test
    void mapsBook() {
        Book book = book(7, "Dune", "Frank Herbert");
        assertThat(mapper.toResponse(book)).isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", true));

        book.setAvailable(false);
        assertThat(mapper.toResponse(book)).isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", false));
    }

    @Test
    void mapsBooksInOrder() {
        assertThat(mapper.toResponses(List.of(book(2, "Emma", "Jane Austen"), book(1, "Dune", "Frank Herbert"))))
                .containsExactly(
                        new BookResponse(2L, "Emma", "Jane Austen", true),
                        new BookResponse(1L, "Dune", "Frank Herbert", true));
    }

    private static Book book(long id, String title, String author) {
        Book book = new Book(title, author);
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }
}
