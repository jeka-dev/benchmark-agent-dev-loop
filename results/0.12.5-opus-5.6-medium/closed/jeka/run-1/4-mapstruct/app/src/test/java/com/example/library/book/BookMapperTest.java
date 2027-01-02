package com.example.library.book;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.test.util.ReflectionTestUtils;

class BookMapperTest {

    private final BookMapper mapper = Mappers.getMapper(BookMapper.class);

    @Test
    void mapsAllFields() {
        Book onLoan = new Book("Dune", "Frank Herbert");
        ReflectionTestUtils.setField(onLoan, "id", 7L);
        onLoan.setAvailable(false);
        Book available = new Book("Emma", "Jane Austen");
        ReflectionTestUtils.setField(available, "id", 8L);

        assertThat(mapper.toResponses(List.of(onLoan, available))).containsExactly(
                new BookResponse(7L, "Dune", "Frank Herbert", false),
                new BookResponse(8L, "Emma", "Jane Austen", true));
    }
}
