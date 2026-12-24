package org.example.library.genre;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants.ComponentModel;
import org.mapstruct.ReportingPolicy;

/** Implemented by MapStruct at build time. */
@Mapper(componentModel = ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface GenreMapper {

    @Mapping(target = "code", expression = "java(genre.name())")
    GenreResponse toResponse(Genre genre);

    List<GenreResponse> toResponses(List<Genre> genres);
}
