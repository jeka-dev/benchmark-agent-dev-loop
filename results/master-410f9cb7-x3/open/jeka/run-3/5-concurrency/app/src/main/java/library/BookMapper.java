package library;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants.ComponentModel;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/** Implemented by MapStruct during the build, which fails if a property of the DTO has no source. */
@Mapper(componentModel = ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BookMapper {

    BookDto toDto(Book book);

    List<BookDto> toDtos(List<Book> books);

}
