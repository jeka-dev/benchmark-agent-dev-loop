package com.example.library;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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

    private static final String EXPORT_HEADER = "id,title,author,available\r\n";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private BookRepository books;

    @Autowired
    private LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        expectExport(EXPORT_HEADER);
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = existingBook("Dune", "Frank Herbert");
        Book lent = new Book("Les Misérables 悲惨世界", "Victor Hugo");
        lent.checkOut();
        long miserables = books.save(lent).getId();

        expectExport(EXPORT_HEADER
                + dune + ",Dune,Frank Herbert,true\r\n"
                + miserables + ",Les Misérables 悲惨世界,Victor Hugo,false\r\n");
    }

    @Test
    void quotesSpecialCharactersOnExport() throws Exception {
        long comma = existingBook("Eats, Shoots & Leaves", "Lynne Truss");
        long quote = existingBook("The \"Best\" Book", "Someone");
        long lineBreak = existingBook("Two\nLines", "Someone");

        expectExport(EXPORT_HEADER
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\r\n"
                + quote + ",\"The \"\"Best\"\" Book\",Someone,true\r\n"
                + lineBreak + ",\"Two\nLines\",Someone,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        existingBook("Emma", "Jane Austen");

        importCsv("""
                title,author
                Dune,Frank Herbert
                "Eats, Shoots & Leaves",Lynne Truss
                "The ""Best"" Book",Someone
                "Two
                Lines",Someone
                Les Misérables 悲惨世界,Victor Hugo
                """)
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$.imported").value(5));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Emma", "Jane Austen", true),
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Eats, Shoots & Leaves", "Lynne Truss", true),
                        tuple("The \"Best\" Book", "Someone", true),
                        tuple("Two\nLines", "Someone", true),
                        tuple("Les Misérables 悲惨世界", "Victor Hugo", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "title,author\nDune,Frank Herbert\n\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void toleratesLineEndingsAndByteOrderMark(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Dune");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void importsNothingWhenCsvIsInvalid(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,   \nPersuasion,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importsNothingWhenAnyValueIsMissing(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));

        assertThat(books.count()).isZero();
    }

    @Test
    void importsNothingWhenTitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",Someone\n")
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportNotInUtf8() throws Exception {
        importCsv("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private long existingBook(String title, String author) {
        return books.save(new Book(title, author)).getId();
    }

    private void expectExport(String csv) throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().bytes(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private ResultActions importCsv(String csv) throws Exception {
        return importCsv(csv.getBytes(StandardCharsets.UTF_8));
    }

    private ResultActions importCsv(byte[] csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv));
    }

}
