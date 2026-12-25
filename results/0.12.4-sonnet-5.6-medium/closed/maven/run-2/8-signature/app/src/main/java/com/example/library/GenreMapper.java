package com.example.library;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface GenreMapper {

    GenreDto toDto(Genre genre);

    List<GenreDto> toDtos(List<Genre> genres);
}
