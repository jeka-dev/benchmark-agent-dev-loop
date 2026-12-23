package com.example.library;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants.ComponentModel;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct during the build. */
@Mapper(componentModel = ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface LoanMapper {

    @Mapping(target = "bookId", source = "book.id")
    LoanDto toDto(Loan loan);

}
