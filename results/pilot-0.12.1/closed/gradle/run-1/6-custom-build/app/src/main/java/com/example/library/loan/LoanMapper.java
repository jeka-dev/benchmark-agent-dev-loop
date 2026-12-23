package com.example.library.loan;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants.ComponentModel;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct at build time; a response field without a source fails the build. */
@Mapper(componentModel = ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LoanMapper {

    @Mapping(target = "bookId", source = "book.id")
    LoanResponse toResponse(Loan loan);
}
