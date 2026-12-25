package org.example.library;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/** The build fails if a property of the DTO is left unmapped. */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface GenreMapper {

    @Mapping(target = "code", expression = "java(genre.name())")
    GenreDto toDto(Genre genre);
}
