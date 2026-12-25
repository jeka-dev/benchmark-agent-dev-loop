package com.example.library;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

// ERROR: a DTO field that cannot be mapped fails the build instead of being left empty.
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookDto toDto(Book book);

    List<BookDto> toDtos(List<Book> books);
}
