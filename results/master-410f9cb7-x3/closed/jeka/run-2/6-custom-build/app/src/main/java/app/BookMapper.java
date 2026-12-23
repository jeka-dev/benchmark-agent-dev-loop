package app;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants.ComponentModel;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/** Implemented by MapStruct during the build, which fails if a field of the DTO has no source. */
@Mapper(componentModel = ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface BookMapper {

    BookDto toDto(Book book);

    List<BookDto> toDtos(List<Book> books);

}
