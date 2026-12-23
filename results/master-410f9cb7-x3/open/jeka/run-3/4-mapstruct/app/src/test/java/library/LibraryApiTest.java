package library;

import com.jayway.jsonpath.JsonPath;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    private static final String X16 = "xxxxxxxxxxxxxxxx";

    private static final long UNKNOWN_ID = 999_999;

    /** 256 characters. */
    private static final String TOO_LONG = X16 + X16 + X16 + X16 + X16 + X16 + X16 + X16
            + X16 + X16 + X16 + X16 + X16 + X16 + X16 + X16;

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
    void createBook_returnsAvailableBook() throws Exception {
        postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "{\"title\": \"\", \"author\": \"" + TOO_LONG + "\"}"
    })
    void createBook_missingValue_returns422(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"title\": \"" + TOO_LONG + "\", \"author\": \"a\"}"})
    void createBook_invalidBody_returns400(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void listBooks_emptyLibrary_returnsEmptyArray() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void listBooks_returnsAllBooks() throws Exception {
        long dune = createBook("Dune", "Frank Herbert");
        long emma = createBook("Emma", "Jane Austen");
        borrow(dune, "Alice");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(dune))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[1].id").value(emma))
                .andExpect(jsonPath("$[1].title").value("Emma"))
                .andExpect(jsonPath("$[1].author").value("Jane Austen"))
                .andExpect(jsonPath("$[1].available").value(true));
    }

    @Test
    void getBook_returnsBook() throws Exception {
        long id = createBook("Dune", "Frank Herbert");

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void getBook_unknown_returns404() throws Exception {
        mvc.perform(get("/books/{id}", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void borrowBook_returnsLoan_andBookIsUnavailable() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postLoan(bookId, "Alice")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(false));

        expectAvailable(bookId, false);
    }

    @Test
    void borrowBook_alreadyOnLoan_returns409() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        borrow(bookId, "Alice");

        postLoan(bookId, "Bob").andExpect(status().isConflict());
        assertEquals(1, loans.count());
    }

    @Test
    void borrowBook_unknownBook_returns404() throws Exception {
        postLoan(UNKNOWN_ID, "Alice").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void borrowBook_missingBorrower_returns422(String body) throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        expectAvailable(bookId, true);
    }

    @Test
    void borrowBook_concurrently_onlyOneSucceeds() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        int requests = 8;

        List<Integer> statuses = runConcurrently(Collections.nCopies(requests, () -> loanStatus(bookId, "Alice")));

        assertEquals(1, Collections.frequency(statuses, 201), statuses::toString);
        assertEquals(requests - 1, Collections.frequency(statuses, 409), statuses::toString);
        assertEquals(1, loans.count());
    }

    @Test
    void borrowBook_fourthLoanOfBorrower_returns409_whateverTheCase() throws Exception {
        borrow(createBook("Book 1", "a"), "Élodie");
        borrow(createBook("Book 2", "a"), "ÉLODIE");
        borrow(createBook("Book 3", "a"), "élodie");
        long fourth = createBook("Book 4", "a");

        postLoan(fourth, "éLODIE").andExpect(status().isConflict());
        expectAvailable(fourth, true);
        assertEquals(3, loans.count());

        postLoan(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void borrowBook_afterReturn_makesRoomForOneLoan() throws Exception {
        long firstLoan = borrow(createBook("Book 1", "a"), "Alice");
        borrow(createBook("Book 2", "a"), "Alice");
        borrow(createBook("Book 3", "a"), "Alice");
        long fourth = createBook("Book 4", "a");
        long fifth = createBook("Book 5", "a");
        postLoan(fourth, "Alice").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());

        postLoan(fourth, "alice").andExpect(status().isCreated());
        postLoan(fifth, "Alice").andExpect(status().isConflict());
    }

    @Test
    void borrowBook_concurrentlyBySameBorrower_neverExceedsLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long bookId = createBook("Book " + i, "a");
            String borrower = i % 2 == 0 ? "Alice" : "ALICE";
            requests.add(() -> loanStatus(bookId, borrower));
        }

        List<Integer> statuses = runConcurrently(requests);

        assertEquals(3, Collections.frequency(statuses, 201), statuses::toString);
        assertEquals(5, Collections.frequency(statuses, 409), statuses::toString);
        assertEquals(3, loans.count());
    }

    @Test
    void returnLoan_returnsClosedLoan_andBookCanBeBorrowedAgain() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Alice"))
                .andExpect(jsonPath("$.returned").value(true));

        expectAvailable(bookId, true);
        postLoan(bookId, "Bob").andExpect(status().isCreated());
    }

    @Test
    void returnLoan_alreadyReturned_returns409_andKeepsCurrentLoan() throws Exception {
        long bookId = createBook("Dune", "Frank Herbert");
        long loanId = borrow(bookId, "Alice");
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrow(bookId, "Bob");

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        expectAvailable(bookId, false);
    }

    @Test
    void returnLoan_unknown_returns404() throws Exception {
        mvc.perform(post("/loans/{id}/return", UNKNOWN_ID)).andExpect(status().isNotFound());
    }

    @Test
    void exportBooks_emptyLibrary_returnsHeaderOnly() throws Exception {
        assertEquals("id,title,author,available\n", exportCsv());
    }

    @Test
    void exportBooks_returnsOneLinePerBook_quotingSpecialValues() throws Exception {
        long plain = books.save(new Book("Les Misérables", "Victor Hugo")).getId();
        long comma = books.save(new Book("Eats, Shoots & Leaves", "Lynne Truss")).getId();
        long quote = books.save(new Book("The \"Best\" Of", "O'Brien")).getId();
        long lineBreak = books.save(new Book("Two\nlines", "日本 太郎")).getId();
        borrow(plain, "Alice");

        assertEquals("id,title,author,available\n"
                + plain + ",Les Misérables,Victor Hugo,false\n"
                + comma + ",\"Eats, Shoots & Leaves\",Lynne Truss,true\n"
                + quote + ",\"The \"\"Best\"\" Of\",O'Brien,true\n"
                + lineBreak + ",\"Two\nlines\",日本 太郎,true\n", exportCsv());
    }

    @Test
    void importBooks_createsAvailableBooks() throws Exception {
        importCsv("""
                title,author
                Les Misérables,Victor Hugo
                "Eats, Shoots & Leaves",Lynne Truss
                "The ""Best"" Of","Two
                lines"
                """)
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\": 3}", JsonCompareMode.STRICT));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("Les Misérables"))
                .andExpect(jsonPath("$[0].author").value("Victor Hugo"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Eats, Shoots & Leaves"))
                .andExpect(jsonPath("$[2].title").value("The \"Best\" Of"))
                .andExpect(jsonPath("$[2].author").value("Two\nlines"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\r\nDune,Frank Herbert\r\n",
            "title,author\nDune,Frank Herbert",
            "\uFEFFtitle,author\nDune,Frank Herbert\n",
            "\uFEFF\"title\",\"author\"\n\"Dune\",\"Frank Herbert\"\n"
    })
    void importBooks_acceptsUsualFileVariants(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
        assertEquals("Dune", books.findAll().getFirst().getTitle());
    }

    @Test
    void importBooks_usesCharsetOfContentType() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isCreated());
        assertEquals("Les Misérables", books.findAll().getFirst().getTitle());
    }

    @Test
    void importBooks_headerOnly_importsNothing() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,1815\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void importBooks_invalidCsv_returns400_andImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\"  \",Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void importBooks_missingValue_returns422_andImportsNothing(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertEquals(0, books.count());
    }

    @Test
    void importBooks_tooLongTitle_returns400_andImportsNothing() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + TOO_LONG + ",a\n").andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void importBooks_malformedUtf8_returns400() throws Exception {
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
        assertEquals(0, books.count());
    }

    @Test
    void importBooks_notCsv_returns415() throws Exception {
        postJson("/books/import", "{}").andExpect(status().isUnsupportedMediaType());
    }

    private String exportCsv() throws Exception {
        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsByteArray();
        return new String(body, StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions postLoan(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private int loanStatus(long bookId, String borrower) throws Exception {
        return postLoan(bookId, borrower).andReturn().getResponse().getStatus();
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> requests) throws Exception {
        List<Integer> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            for (Future<Integer> result : executor.invokeAll(requests)) {
                results.add(result.get());
            }
        }
        return results;
    }

    private long createBook(String title, String author) throws Exception {
        return idOf(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"" + author + "\"}")
                .andExpect(status().isCreated()));
    }

    private long borrow(long bookId, String borrower) throws Exception {
        return idOf(postLoan(bookId, borrower).andExpect(status().isCreated()));
    }

    private void expectAvailable(long bookId, boolean available) throws Exception {
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(available));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

}
