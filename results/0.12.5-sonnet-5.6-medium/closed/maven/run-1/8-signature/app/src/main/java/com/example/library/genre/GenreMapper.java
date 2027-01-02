package com.example.library.genre;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface GenreMapper {

    GenreResponse toResponse(Genre genre);

    List<GenreResponse> toResponses(List<Genre> genres);
}
