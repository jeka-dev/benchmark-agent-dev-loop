package com.example.library.book;

import com.example.library.BadRequestException;
import com.example.library.BlankValueException;
import com.example.library.NotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final BookMapper mapper;
    private final Validator validator;

    BookService(BookRepository books, BookMapper mapper, Validator validator) {
        this.books = books;
        this.mapper = mapper;
        this.validator = validator;
    }

    @Transactional
    public BookResponse create(BookRequest request) {
        return mapper.toResponse(books.save(toBook(request)));
    }

    public List<BookResponse> findAll() {
        return books.findAll(Sort.by("id")).stream().map(mapper::toResponse).toList();
    }

    public BookResponse findById(Long id) {
        return books.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Book " + id + " not found"));
    }

    public byte[] exportCsv() {
        return BookCsv.write(findAll());
    }

    /** Imports all the books, or none of them if any is invalid. */
    @Transactional
    public ImportResponse importCsv(byte[] csv, Charset charset) {
        List<BookRequest> requests = BookCsv.read(csv, charset);
        for (int i = 0; i < requests.size(); i++) {
            checkValid(requests.get(i), i + 2); // record 1 is the header
        }
        books.saveAll(requests.stream().map(BookService::toBook).toList());
        return new ImportResponse(requests.size());
    }

    private void checkValid(BookRequest request, int recordNumber) {
        Set<ConstraintViolation<BookRequest>> violations = validator.validate(request);
        for (var violation : violations) {
            if (violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank) {
                throw new BlankValueException(describe(violation, recordNumber));
            }
        }
        if (!violations.isEmpty()) {
            throw new BadRequestException(describe(violations.iterator().next(), recordNumber));
        }
    }

    private static String describe(ConstraintViolation<BookRequest> violation, int recordNumber) {
        return "Record %d: %s %s".formatted(recordNumber, violation.getPropertyPath(), violation.getMessage());
    }

    private static Book toBook(BookRequest request) {
        return new Book(request.title(), request.author());
    }
}
