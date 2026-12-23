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
    private MockMvc mvc;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @Autowired
    private LoanService loanService;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void export_emptyLibrary_returnsHeaderOnly() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\n");
    }

    @Test
    void export_returnsOneLinePerBook() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        loanService.borrow(emma, "Alice");

        assertThat(export()).isEqualTo("""
                id,title,author,available
                %d,Dune,Frank Herbert,true
                %d,Emma,Jane Austen,false
                """.formatted(dune, emma));
    }

    @Test
    void export_quotesSpecialCharacters() throws Exception {
        long comma = createBook("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = createBook("The \"Best\" Of", "Someone");
        long lineBreak = createBook("Two\nlines", "Someone");

        assertThat(export()).isEqualTo("id,title,author,available\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\n"
                + quote + ",\"The \"\"Best\"\" Of\",Someone,true\n"
                + lineBreak + ",\"Two\nlines\",Someone,true\n");
    }

    @Test
    void export_isUtf8() throws Exception {
        long id = createBook("Les Misérables 悲惨世界", "Victor Hugo");

        assertThat(export()).contains(id + ",Les Misérables 悲惨世界,Victor Hugo,true");
    }

    @Test
    void import_createsAvailableBooks() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\nEmma,Jane Austen\n")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(tuple("Dune", "Frank Herbert", true), tuple("Emma", "Jane Austen", true));
    }

    @Test
    void import_readsQuotedValuesAndUtf8() throws Exception {
        importCsv("title,author\r\n\"Eats, \"\"Shoots\"\"\nLeaves\",Zoë 悲\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor)
                .containsExactly(tuple("Eats, \"Shoots\"\nLeaves", "Zoë 悲"));
    }

    @Test
    void import_acceptsByteOrderMarkAndNoFinalLineBreak() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void import_headerOnly_importsNothing() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n  ,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n"})
    void import_missingOrBlankValue_returns422AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "author,title\nFrank Herbert,Dune\n",
            "Dune,Frank Herbert\n",
            ""})
    void import_invalidCsv_returns400AndImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void import_tooLongTitle_returns400AndImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void import_notCsv_returns415() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private long createBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

}
