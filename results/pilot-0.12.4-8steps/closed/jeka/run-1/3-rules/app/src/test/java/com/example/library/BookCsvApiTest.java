package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.example.library.loan.LoanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BookCsvApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @Autowired
    LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooks() throws Exception {
        Long dune = createBook("Dune", "Frank Herbert");
        Long therese = createBook("Thérèse Raquin", "Émile Zola");
        loanService.borrow(dune, "Alice");

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + therese + ",Thérèse Raquin,Émile Zola,true\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        Long id = createBook("The \"Best\" Of", "Doe, John");
        Long multiline = createBook("Line 1\nLine 2", "Anyone");

        assertThat(export()).isEqualTo(
                "id,title,author,available\r\n"
                + id + ",\"The \"\"Best\"\" Of\",\"Doe, John\",true\r\n"
                + multiline + ",\"Line 1\nLine 2\",Anyone,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Dune,Frank Herbert
                "The ""Best"" Of","Doe, John"
                "Line 1
                Line 2",Émile Zola
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.imported").value(3));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("The \"Best\" Of", "Doe, John", true),
                        tuple("Line 1\nLine 2", "Émile Zola", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",  // Windows line breaks
            "title,author\nDune,Frank Herbert",        // no final line break
            "\uFEFFtitle,author\nDune,Frank Herbert\n" // byte order mark
    })
    void importsCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll()).extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void importsWithCharsetOfContentType() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nGerminal,Émile Zola\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getAuthor).containsExactly("Émile Zola");
    }

    @Test
    void importsNothingWhenThereIsOnlyTheHeader() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",                                 // no header
            "author,title\nFrank Herbert,Dune\n",                   // wrong header
            "title,author\nDune,Frank Herbert\nEmma,Austen,1815\n", // extra value
            "title,author\nDune,Frank Herbert\n\"Emma,Austen\n",    // quote not closed
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Austen\n"  // text after the closing quote
    })
    void importsNothingWhenCsvIsInvalid(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",  // no title
            "title,author\nDune,Frank Herbert\nEmma,\n",         // no author
            "title,author\nDune,Frank Herbert\n\"  \",Austen\n", // blank title
            "title,author\nDune,Frank Herbert\nEmma,  \n",       // blank author
            "title,author\nDune,Frank Herbert\nEmma\n"           // only one value
    })
    void importsNothingWhenValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Anyone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenEncodingIsInvalid() throws Exception {
        mvc.perform(post("/books/import")
                        .contentType("text/csv")
                        .content("title,author\nGerminal,Émile Zola\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private Long createBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
