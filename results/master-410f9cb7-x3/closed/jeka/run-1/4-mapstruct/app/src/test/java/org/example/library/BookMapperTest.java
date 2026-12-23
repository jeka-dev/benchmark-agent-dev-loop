package org.example.library;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class BookMapperTest {

    private final BookMapper mapper = Mappers.getMapper(BookMapper.class);

    @Test
    void mapsBook() {
        assertThat(mapper.toDto(book(7, "Dune", "Frank Herbert")))
                .isEqualTo(new BookDto(7, "Dune", "Frank Herbert", true));
    }

    @Test
    void mapsBorrowedBook() {
        Book book = book(7, "Dune", "Frank Herbert");
        book.markBorrowed();
        assertThat(mapper.toDto(book).available()).isFalse();
    }

    @Test
    void mapsBooksInOrder() {
        assertThat(mapper.toDtos(List.of(book(2, "Emma", "Jane Austen"), book(1, "Dune", "Frank Herbert"))))
                .containsExactly(
                        new BookDto(2, "Emma", "Jane Austen", true),
                        new BookDto(1, "Dune", "Frank Herbert", true));
    }

    private static Book book(long id, String title, String author) {
        Book book = new Book(title, author);
        ReflectionTestUtils.setField(book, "id", id); // normally set by JPA
        return book;
    }

}
