package com.example.library.book;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants.ComponentModel;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct at build time; a response field without a source fails the build. */
@Mapper(componentModel = ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookResponse toResponse(Book book);

    List<BookResponse> toResponses(List<Book> books);
}
