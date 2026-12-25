package com.example.library.book;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

// ERROR: fail the build if a DTO field has no source.
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookResponse toResponse(Book book);
}
