package com.example.library;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct at compile time. A response field without source fails the build. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface LoanMapper {

    @Mapping(target = "bookId", source = "book.id")
    LoanResponse toResponse(Loan loan);

}
