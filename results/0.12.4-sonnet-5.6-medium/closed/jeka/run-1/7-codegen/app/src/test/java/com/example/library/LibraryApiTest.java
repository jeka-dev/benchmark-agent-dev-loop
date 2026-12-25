package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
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

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    BookRepository books;

    @Autowired
    LoanRepository loans;

    @BeforeEach
    void emptyLibrary() {
        loans.deleteAll();
        books.deleteAll();
    }

    @Test
    void createsListsAndGetsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        int id = createBook();

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Herbert"))
                .andExpect(jsonPath("$.available").value(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Herbert\"}",
            "{\"title\":\" \",\"author\":\"Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"Herbert\"}"
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedOrTooLongBookAsBadRequest() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"Herbert\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        int bookId = createBook();

        String loan = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ada\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(loan, "$.id");

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"  \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        int bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void limitsBorrowerToThreeBooksIgnoringCase() throws Exception {
        int first = JsonPath.read(borrow(createBook(), "Ada")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        borrow(createBook(), "ADA").andExpect(status().isCreated());
        borrow(createBook(), "ada").andExpect(status().isCreated());
        int fourth = createBook();

        borrow(fourth, "aDa").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Ada").andExpect(status().isCreated());
        borrow(createBook(), "Ada").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsRespectTheLimit() throws Exception {
        List<Callable<Integer>> borrows = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            int bookId = createBook();
            borrows.add(() -> borrow(bookId, "Ada").andReturn().getResponse().getStatus());
        }

        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Integer> statuses = executor.invokeAll(borrows).stream().map(future -> future.resultNow()).toList();

            assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(5);
        }
        assertThat(loans.count()).isEqualTo(3);
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ada\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsLendTheBookOnce() throws Exception {
        int bookId = createBook();
        Callable<Integer> borrow = () -> postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ada\"}")
                .andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Integer> statuses = executor.invokeAll(IntStream.range(0, 8).mapToObj(i -> borrow).toList())
                    .stream().map(future -> future.resultNow()).toList();

            assertThat(statuses).containsOnlyOnce(201).filteredOn(s -> s == 409).hasSize(7);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void exportsBooksAsCsv() throws Exception {
        postJson("/books", """
                {"title": "Emma, \\"a novel\\"", "author": "Zoë\\nAusten"}""")
                .andExpect(status().isCreated());
        Long id = books.findAll().getFirst().getId();

        var response = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse();

        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(
                "id,title,author,available\r\n" + id + ",\"Emma, \"\"a novel\"\"\",\"Zoë\nAusten\",true\r\n");
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void importsBooksFromCsv() throws Exception {
        postCsv("\uFEFFtitle,author\r\nDune,Herbert\r\n\"Emma, \"\"a novel\"\"\",\"Zoë\nAusten\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Dune", "Herbert", true),
                        tuple("Emma, \"a novel\"", "Zoë\nAusten", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsInvalidCsvAndImportsNothing(String body) throws Exception {
        postCsv(body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Austen\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nDune,Herbert\n   \n",
            // A blank value wins over another kind of error on an earlier line
            "title,author\nDune,Herbert,extra\nEmma,\n"
    })
    void rejectsMissingOrBlankCsvValuesAndImportsNothing(String body) throws Exception {
        postCsv(body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    private ResultActions postCsv(String body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body.getBytes(StandardCharsets.UTF_8)));
    }

    private int createBook() throws Exception {
        String book = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(book, "$.id");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
