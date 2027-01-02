package com.example.library;

import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Converts books to and from UTF-8 CSV. */
@Component
public class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private final Validator validator;

    public BookCsv(Validator validator) {
        this.validator = validator;
    }

    public byte[] write(List<BookResponse> books) {
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Reads and validates the whole file, so that nothing is returned if any line is bad. */
    public List<BookRequest> read(byte[] body) {
        List<CSVRecord> records = parse(decode(body));
        if (records.isEmpty()) {
            throw missingValue("The file is empty");
        }
        if (!records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be: title,author");
        }
        var requests = new ArrayList<BookRequest>();
        // A missing or blank value anywhere in the file wins over other faults, so those are held back.
        ResponseStatusException otherFault = null;
        for (CSVRecord record : records.subList(1, records.size())) {
            // The header is record 1. A quoted value may span lines, so records are counted, not lines.
            String where = "Record " + record.getRecordNumber();
            var request = new BookRequest(value(record, 0), value(record, 1));
            var violations = validator.validate(request);
            if (violations.stream().anyMatch(violation ->
                    violation.getConstraintDescriptor().getAnnotation() instanceof NotBlank)) {
                throw missingValue(where + " has a missing or blank title or author");
            }
            if (otherFault == null && record.size() > IMPORT_HEADER.size()) {
                otherFault = badRequest(where + " has more than 2 values");
            }
            if (otherFault == null && !violations.isEmpty()) {
                otherFault = badRequest(where + " has an overlong title or author");
            }
            requests.add(request);
        }
        if (otherFault != null) {
            throw otherFault;
        }
        return requests;
    }

    private static String value(CSVRecord record, int index) {
        return index < record.size() ? record.get(index) : null;
    }

    private static String decode(byte[] body) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheet applications often start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The file is not valid UTF-8");
        }
    }

    private static List<CSVRecord> parse(String text) {
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(text))) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static ResponseStatusException missingValue(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
