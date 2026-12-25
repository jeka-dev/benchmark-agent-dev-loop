package com.example.library;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface GenreMapper {

    @Mapping(target = "code", expression = "java(genre.name())")
    @Mapping(target = "label", expression = "java(genre.label())")
    @Mapping(target = "shelf", expression = "java(genre.shelf())")
    @Mapping(target = "minAge", expression = "java(genre.minAge())")
    GenreResponse toResponse(Genre genre);

    List<GenreResponse> toResponses(List<Genre> genres);
}
