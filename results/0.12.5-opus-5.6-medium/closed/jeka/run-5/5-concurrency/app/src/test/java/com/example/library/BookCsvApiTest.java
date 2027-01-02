package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

    @Autowired
    MockMvcTester mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    LibraryService library;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWhenEmpty() {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() {
        long plain = library.createBook("Les Misérables", "Victor Hugo").id();
        long comma = library.createBook("Dune", "Herbert, Frank").id();
        long quote = library.createBook("The \"Best\" Book", "Someone").id();
        long lineBreak = library.createBook("Two\nlines", "Someone").id();
        library.borrowBook(comma, "Alice");

        assertThat(export()).isEqualTo(String.join("\r\n",
                "id,title,author,available",
                plain + ",Les Misérables,Victor Hugo,true",
                comma + ",Dune,\"Herbert, Frank\",false",
                quote + ",\"The \"\"Best\"\" Book\",Someone,true",
                lineBreak + ",\"Two\nlines\",Someone,true",
                ""));
    }

    @Test
    void importsBooks() {
        String csv = """
                title,author
                Les Misérables,Victor Hugo
                Dune,"Herbert, Frank"
                "The ""Best"" Book",Someone
                "Two
                lines",Someone
                """;

        assertThat(importCsv(csv)).hasStatus(201).bodyJson().isStrictlyEqualTo("{\"imported\": 4}");
        assertThat(library.listBooks())
                .extracting(BookResponse::title, BookResponse::author, BookResponse::available)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Dune", "Herbert, Frank", true),
                        tuple("The \"Best\" Book", "Someone", true),
                        tuple("Two\nlines", "Someone", true));
    }

    @Test
    void importsFileWithByteOrderMarkAndWindowsLineBreaks() {
        assertThat(importCsv("\uFEFFtitle,author\r\nDune,Frank Herbert\r\n")).hasStatus(201);
        assertThat(library.listBooks()).extracting(BookResponse::title).containsExactly("Dune");
    }

    @Test
    void importsNothingWhenThereIsOnlyHeader() {
        assertThat(importCsv("title,author")).hasStatus(201).bodyJson().isStrictlyEqualTo("{\"imported\": 0}");
    }

    @Test
    void usesCharsetOfContentType() {
        assertThat(importCsv("title,author\nÉmile,Rousseau", "text/csv;charset=ISO-8859-1",
                StandardCharsets.ISO_8859_1)).hasStatus(201);
        assertThat(library.listBooks()).extracting(BookResponse::title).containsExactly("Émile");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert",
            "author,title\nFrank Herbert,Dune",
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen"})
    void importsNothingFromInvalidCsv(String csv) {
        assertThat(importCsv(csv)).hasStatus(400);
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen",
            "title,author\nDune,Frank Herbert\nEmma,",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen",
            "title,author\nDune,Frank Herbert\nEmma"})
    void importsNothingWhenValueIsMissing(String csv) {
        assertThat(importCsv(csv)).hasStatus(422).bodyJson().extractingPath("$.status").isEqualTo(422);
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsTooLongTitleAndInvalidEncoding() {
        assertThat(importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone")).hasStatus(400);
        assertThat(importCsv("title,author\nÉmile,Rousseau", "text/csv", StandardCharsets.ISO_8859_1))
                .hasStatus(400);
        assertThat(books.count()).isZero();
    }

    private String export() {
        MvcTestResult result = mvc.get().uri("/books/export").exchange();
        assertThat(result).hasStatusOk().hasContentType("text/csv;charset=UTF-8");
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private MvcTestResult importCsv(String csv) {
        return importCsv(csv, "text/csv", StandardCharsets.UTF_8);
    }

    private MvcTestResult importCsv(String csv, String contentType, Charset charset) {
        return mvc.post().uri("/books/import").header("Content-Type", contentType)
                .content(csv.getBytes(charset)).exchange();
    }
}
