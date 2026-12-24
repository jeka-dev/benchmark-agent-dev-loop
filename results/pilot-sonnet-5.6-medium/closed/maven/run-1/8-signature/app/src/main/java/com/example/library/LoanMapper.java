package com.example.library;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/** The build fails if a property of the DTO is left unmapped. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LoanMapper {

    // Reading the id of a lazy association does not load the book.
    @Mapping(target = "bookId", source = "book.id")
    LoanResponse toResponse(Loan loan);
}
