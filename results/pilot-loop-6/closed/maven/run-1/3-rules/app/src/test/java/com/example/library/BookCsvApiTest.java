package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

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
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithTheirAvailability() throws Exception {
        long dune = library.createBook("Dune", "Frank Herbert").id();
        long miserables = library.createBook("Les Misérables – 悲惨世界", "Victor Hugo").id();
        library.borrowBook(dune, "Alice");

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + dune + ",Dune,Frank Herbert,false\r\n"
                + miserables + ",Les Misérables – 悲惨世界,Victor Hugo,true\r\n");
    }

    @Test
    void exportQuotesSpecialCharacters() throws Exception {
        long comma = library.createBook("Eats, Shoots & Leaves", "Truss, Lynne").id();
        long quote = library.createBook("The \"Best\" Of", "A").id();
        long lineBreak = library.createBook("Two\nLines", "B").id();

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + comma + ",\"Eats, Shoots & Leaves\",\"Truss, Lynne\",true\r\n"
                + quote + ",\"The \"\"Best\"\" Of\",A,true\r\n"
                + lineBreak + ",\"Two\nLines\",B,true\r\n");
    }

    @Test
    void exportsCsvWhateverTheAcceptHeader() throws Exception {
        mvc.perform(get("/books/export").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "Eats, Shoots & Leaves","Truss, Lynne"
                "The ""Best"" Of
                2026",A
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}", JsonCompareMode.STRICT));

        assertThat(library.listBooks())
                .extracting(BookResponse::title, BookResponse::author, BookResponse::available)
                .containsExactly(
                        tuple("Les Misérables", "Victor Hugo", true),
                        tuple("Eats, Shoots & Leaves", "Truss, Lynne", true),
                        tuple("The \"Best\" Of\n2026", "A", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "title,author\nDune,Frank Herbert\n\n",
            "\uFEFFtitle,author\nDune,Frank Herbert\n"
    })
    void importsCommonCsvVariants(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 1}", JsonCompareMode.STRICT));

        assertThat(library.listBooks()).extracting(BookResponse::title, BookResponse::author)
                .containsExactly(tuple("Dune", "Frank Herbert"));
    }

    @Test
    void importsNothingFromAHeaderAlone() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 0}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // after a valid line
            "title,author\nDune,Frank Herbert\n,Victor Hugo\n",
            "title,author\nDune,Frank Herbert\nLes Misérables,   \n",
            "title,author\nDune,Frank Herbert\n\"\",\"\"\n",
            "title,author\nDune,Frank Herbert\nLes Misérables\n",
            // before a valid line
            "title,author\n,Victor Hugo\nDune,Frank Herbert\n"
    })
    void importsNothingIfAValueIsMissing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // too many values
            "title,author\nDune,Frank Herbert\nLes Misérables,Victor,Hugo\n",
            // malformed quoting
            "title,author\nDune,Frank Herbert\n\"Les Misérables,Victor Hugo\n",
            "title,author\nDune,Frank Herbert\n\"Les\" Misérables,Victor Hugo\n",
            // wrong or missing header
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            ""
    })
    void importsNothingFromAMalformedCsv(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsAnImportWhichIsNotCsv() throws Exception {
        mvc.perform(post("/books/import").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String export() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    /** Sends UTF-8 bytes without declaring a charset, as most clients do. */
    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
