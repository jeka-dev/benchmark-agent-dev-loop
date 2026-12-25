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
        Book book = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(book, "id", 7L);
        BookResponse available = new BookResponse(7L, "Dune", "Frank Herbert", true);

        assertThat(mapper.toResponse(book)).isEqualTo(available);
        assertThat(mapper.toResponses(List.of(book))).containsExactly(available);

        book.setAvailable(false);
        assertThat(mapper.toResponse(book)).isEqualTo(new BookResponse(7L, "Dune", "Frank Herbert", false));
    }
}
