package com.example.library;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct at build time. A DTO field left unmapped fails the build. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookResponse toResponse(Book book);

    List<BookResponse> toResponses(List<Book> books);
}
