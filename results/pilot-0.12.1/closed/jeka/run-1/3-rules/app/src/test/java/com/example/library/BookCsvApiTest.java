package com.example.library;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
    private LibraryService library;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void exportsOnlyHeaderWhenLibraryIsEmpty() throws Exception {
        assertEquals("id,title,author,available\r\n", exportCsv());
    }

    @Test
    void exportsBooks() throws Exception {
        long dune = library.addBook("Dune", "Frank Herbert").id();
        long miserables = library.addBook("Les Misérables", "Victor Hugo 雨果").id();
        library.borrowBook(dune, "Alice");

        assertEquals("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables,Victor Hugo 雨果,true\r\n", exportCsv());
    }

    @Test
    void exportQuotesSpecialValues() throws Exception {
        long comma = library.addBook("Eats, Shoots", "Truss, Lynne").id();
        long quote = library.addBook("The \"Best\"", "A").id();
        long lineBreak = library.addBook("Two\nlines", "B").id();

        assertEquals("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots\",\"Truss, Lynne\",true\r\n"
                + quote + ",\"The \"\"Best\"\"\",A,true\r\n"
                + lineBreak + ",\"Two\nlines\",B,true\r\n", exportCsv());
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "Eats, Shoots","Truss, ""Lynne\"""
                "Two
                lines",雨果
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}"));

        assertEquals(List.of("Les Misérables|Victor Hugo", "Eats, Shoots|Truss, \"Lynne\"", "Two\nlines|雨果"),
                titlesAndAuthors());
        mvc.perform(get("/books")).andExpect(jsonPath("$[0].available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n\n"
    })
    void importAcceptsUsualCsvVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));

        assertEquals(List.of("Dune|Frank Herbert"), titlesAndAuthors());
    }

    @Test
    void importsNoBookFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n,Austen\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\"  \",Austen\n",
            "title,author\nDune,Herbert\nEmma,  \nPersuasion,Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void importsNothingWhenAValueIsMissingOrBlank(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\nEmma,Austen,1815\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "title,author\nDune,Herbert\n\"Em\"ma,Austen\n",
            "author,title\nHerbert,Dune\n",
            "Dune,Herbert\n",
            "\n",
            ""
    })
    void importsNothingFromInvalidCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertEquals(0, books.count());
    }

    @Test
    void importsNothingWhenATitleIsTooLong() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());

        assertEquals(0, books.count());
    }

    @Test
    void blankAuthorPrevailsOverTooLongTitle() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",\n").andExpect(status().isUnprocessableContent());
    }

    @Test
    void importErrorTellsTheInvalidBook() throws Exception {
        importCsv("title,author\nDune,Herbert\nEmma,\n")
                .andExpect(jsonPath("$.detail").value(startsWith("Book 2: author ")));
    }

    @Test
    void importRejectsOtherContentTypes() throws Exception {
        mvc.perform(post("/books/import").contentType("application/json").content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String exportCsv() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    /** Sends UTF-8 without declaring it, as most clients do. */
    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private List<String> titlesAndAuthors() {
        return books.findAll(Sort.by("id")).stream().map(b -> b.getTitle() + "|" + b.getAuthor()).toList();
    }

}
