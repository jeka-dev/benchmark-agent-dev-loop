package com.example.library.book;

import com.example.library.error.BadRequestException;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.MediaType;

/** Converts books to and from CSV (RFC 4180). */
final class BookCsv {

    private static final List<String> IMPORT_HEADER = List.of("title", "author");
    private static final CSVFormat EXPORT_FORMAT = CSVFormat.RFC4180.builder()
            .setHeader("id", "title", "author", "available")
            .get();
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.RFC4180.builder()
            .setIgnoreEmptyLines(true)
            .get();

    private BookCsv() {
    }

    static String write(List<BookResponse> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, EXPORT_FORMAT)) {
            for (BookResponse book : books) {
                printer.printRecord(book.id(), book.title(), book.author(), book.available());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Checks the structure of the file only; missing and blank values are left for the service to reject. */
    static List<CreateBookRequest> read(byte[] body, MediaType contentType) {
        List<CSVRecord> records = parse(decode(body, contentType));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw new BadRequestException("The first line must be " + String.join(",", IMPORT_HEADER));
        }
        return records.stream().skip(1).map(BookCsv::toRequest).toList();
    }

    private static CreateBookRequest toRequest(CSVRecord record) {
        if (record.size() > IMPORT_HEADER.size()) {
            throw new BadRequestException("Book %d of the import must have %d values but has %d"
                    .formatted(record.getRecordNumber() - 1, IMPORT_HEADER.size(), record.size()));
        }
        // On a line that is too short, the author is a missing value like any other.
        return new CreateBookRequest(record.get(0), record.size() > 1 ? record.get(1) : null);
    }

    private static List<CSVRecord> parse(String csv) {
        try (CSVParser parser = CSVParser.parse(new StringReader(csv), IMPORT_FORMAT)) {
            return parser.getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw new BadRequestException("Malformed CSV: " + e.getMessage());
        }
    }

    private static String decode(byte[] body, MediaType contentType) {
        if (body == null) {
            return "";
        }
        Charset charset = contentType != null && contentType.getCharset() != null
                ? contentType.getCharset()
                : StandardCharsets.UTF_8;
        try {
            // Unlike new String(...), this rejects invalid bytes instead of silently replacing them.
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            // Spreadsheets commonly start UTF-8 files with a byte order mark.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The body is not valid " + charset.name() + " text");
        }
    }
}
