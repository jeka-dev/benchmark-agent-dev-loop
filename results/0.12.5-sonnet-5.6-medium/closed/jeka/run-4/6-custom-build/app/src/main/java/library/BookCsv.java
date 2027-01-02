package library;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class BookCsv {

    // Empty lines are kept, to be rejected as lines with blank values
    private static final CSVFormat IMPORT_FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();
    private static final List<String> IMPORT_HEADER = List.of("title", "author");

    private BookCsv() {
    }

    static String write(List<Book> books) {
        StringBuilder csv = new StringBuilder();
        try (CSVPrinter printer = new CSVPrinter(csv, CSVFormat.DEFAULT)) {
            printer.printRecord("id", "title", "author", "available");
            for (Book book : books) {
                printer.printRecord(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return csv.toString();
    }

    /** Reads all the books, or fails with a 422 if a value is missing or blank, a 400 if anything else is invalid. */
    static List<Book> read(byte[] body, Charset charset) {
        List<CSVRecord> records = parse(decode(body, charset));
        if (records.isEmpty() || !records.getFirst().toList().equals(IMPORT_HEADER)) {
            throw badRequest("The first line must be 'title,author'");
        }
        List<CSVRecord> lines = records.subList(1, records.size());
        // Checked on all the lines first: a blank value gives a 422 even if an earlier line has another error
        lines.forEach(BookCsv::requireValues);
        return lines.stream().map(BookCsv::toBook).toList();
    }

    private static String decode(byte[] body, Charset charset) {
        try {
            // Unlike new String(), the decoder fails on invalid bytes instead of replacing them
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw badRequest("The body is not valid " + charset);
        }
    }

    private static List<CSVRecord> parse(String text) {
        try {
            return IMPORT_FORMAT.parse(new StringReader(text)).getRecords();
        } catch (IOException | UncheckedIOException e) {
            throw badRequest("Malformed CSV");
        }
    }

    private static void requireValues(CSVRecord record) {
        if (record.size() < 2 || record.get(0).isBlank() || record.get(1).isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Missing or blank value in record " + record.getRecordNumber());
        }
    }

    private static Book toBook(CSVRecord record) {
        if (record.size() != 2 || record.get(0).length() > 255 || record.get(1).length() > 255) {
            throw badRequest("Invalid record " + record.getRecordNumber());
        }
        return new Book(record.get(0), record.get(1));
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
