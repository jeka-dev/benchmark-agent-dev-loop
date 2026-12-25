package com.example.library.loan;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

// ERROR: fail the build if a DTO field has no source.
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LoanMapper {

    // Reading the id of a lazy association does not load the book.
    @Mapping(target = "bookId", source = "book.id")
    LoanResponse toResponse(Loan loan);
}
