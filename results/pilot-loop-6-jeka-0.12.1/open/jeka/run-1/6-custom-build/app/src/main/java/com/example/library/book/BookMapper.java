package com.example.library.book;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/** Implemented by MapStruct at compile time. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookResponse toResponse(Book book);

    List<BookResponse> toResponses(List<Book> books);

}
