package com.example.library;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LoanMapper {

    // Reading the id of the lazy book association does not load the book.
    @Mapping(target = "bookId", source = "book.id")
    LoanDto toDto(Loan loan);
}
