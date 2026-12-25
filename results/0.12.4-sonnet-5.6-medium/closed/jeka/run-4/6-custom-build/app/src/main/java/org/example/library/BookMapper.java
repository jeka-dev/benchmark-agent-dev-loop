package org.example.library;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/** The build fails if a property of the DTO is left unmapped. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookDto toDto(Book book);

    List<BookDto> toDtos(List<Book> books);
}
