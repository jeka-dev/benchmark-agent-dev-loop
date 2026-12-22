package com.example.library.book;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BookMapperTest {

    private final BookMapper mapper = Mappers.getMapper(BookMapper.class);

    @Test
    void mapsBooks() {
        Book dune = book(1, "Dune", "Frank Herbert");
        Book emma = book(2, "Emma", "Jane Austen");
        emma.checkOut();

        assertThat(mapper.toResponse(dune)).isEqualTo(new BookResponse(1L, "Dune", "Frank Herbert", true));
        assertThat(mapper.toResponses(List.of(dune, emma))).containsExactly(
                new BookResponse(1L, "Dune", "Frank Herbert", true),
                new BookResponse(2L, "Emma", "Jane Austen", false));
    }

    private static Book book(long id, String title, String author) {
        Book book = new Book(title, author);
        ReflectionTestUtils.setField(book, "id", id);
        return book;
    }

}
