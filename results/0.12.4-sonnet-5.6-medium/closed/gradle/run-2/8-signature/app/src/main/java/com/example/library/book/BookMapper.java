package com.example.library.book;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface BookMapper {

    BookResponse toResponse(Book book);

    List<BookResponse> toResponses(List<Book> books);
}
