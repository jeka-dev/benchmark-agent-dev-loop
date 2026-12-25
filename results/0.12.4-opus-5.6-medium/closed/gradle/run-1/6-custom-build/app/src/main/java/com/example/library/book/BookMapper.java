package com.example.library.book;

import java.util.List;
import org.mapstruct.Mapper;

@Mapper
public interface BookMapper {

    BookResponse toResponse(Book book);

    List<BookResponse> toResponses(List<Book> books);
}
