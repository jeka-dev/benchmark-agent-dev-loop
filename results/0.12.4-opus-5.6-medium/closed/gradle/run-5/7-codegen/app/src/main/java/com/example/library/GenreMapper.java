package com.example.library;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface GenreMapper {

    GenreResponse toResponse(Genre genre);

    List<GenreResponse> toResponses(List<Genre> genres);
}
