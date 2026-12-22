package com.example.library.loan;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct at compile time. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LoanMapper {

    @Mapping(target = "bookId", source = "book.id")
    LoanResponse toResponse(Loan loan);

}
