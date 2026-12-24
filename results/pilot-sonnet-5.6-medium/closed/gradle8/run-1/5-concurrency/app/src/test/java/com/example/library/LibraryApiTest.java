package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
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
    void startsEmpty() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]", JsonCompareMode.STRICT));
    }

    @Test
    void createsListsAndFetchesBooks() throws Exception {
        long id = id(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true)));

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\":\"A\"}",
            "{\"title\":\"T\"}",
            "{\"title\":\"  \",\"author\":\"A\"}",
            "{\"title\":\"T\",\"author\":\"\"}",
            "{}"
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableEntity());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsExactlyTheContractFields() throws Exception {
        long bookId = createBook();
        String book = "{\"id\":" + bookId + ",\"title\":\"Emma\",\"author\":\"Jane Austen\",\"available\":true}";
        mvc.perform(get("/books/{id}", bookId)).andExpect(content().json(book, JsonCompareMode.STRICT));
        mvc.perform(get("/books")).andExpect(content().json("[" + book + "]", JsonCompareMode.STRICT));

        var borrowed = borrow(bookId);
        long loanId = id(borrowed);
        String loan = "{\"id\":" + loanId + ",\"bookId\":" + bookId + ",\"borrower\":\"Ann\",\"returned\":";
        borrowed.andExpect(content().json(loan + "false}", JsonCompareMode.STRICT));
        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(content().json(loan + "true}", JsonCompareMode.STRICT));
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();

        long loanId = id(borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false)));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        borrow(bookId).andExpect(status().isCreated());
        // Returning the old loan again must not free the newly borrowed book.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"   \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        borrow(999999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook();
        var start = new CountDownLatch(1);
        Callable<Integer> attempt = () -> {
            start.await();
            return borrow(bookId).andReturn().getResponse().getStatus();
        };

        try (var executor = Executors.newFixedThreadPool(8)) {
            var results = IntStream.range(0, 8).mapToObj(i -> executor.submit(attempt)).toList();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void rejectsUnreadableBody(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
    }

    @Test
    void limitsBorrowerToThreeOpenLoansIgnoringCase() throws Exception {
        long loanId = id(borrowAs(createBook(), "Émile").andExpect(status().isCreated()));
        borrowAs(createBook(), "ÉMILE").andExpect(status().isCreated());
        borrowAs(createBook(), "émile").andExpect(status().isCreated());
        long fourth = createBook();

        borrowAs(fourth, "éMILE").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrowAs(createBook(), "Ann").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk());
        borrowAs(fourth, "Émile").andExpect(status().isCreated());
        borrowAs(createBook(), "Émile").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsRespectTheLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook());
        }
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(8)) {
            var results = bookIds.stream().map(bookId -> executor.submit(() -> {
                start.await();
                return borrowAs(bookId, "Ann").andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(3);
        }
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void exportsHeaderOnlyWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book first = books.save(new Book("Emma, \"annotated\"", "Zoë\nAusten"));
        Book second = books.save(new Book("Dune", "Frank Herbert"));
        borrow(second.getId()).andExpect(status().isCreated());

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo("id,title,author,available\r\n"
                + first.getId() + ",\"Emma, \"\"annotated\"\"\",\"Zoë\nAusten\",true\r\n"
                + second.getId() + ",Dune,Frank Herbert,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\n\"Emma, \"\"annotated\"\"\",\"Zoë\nAusten\"\r\nDune,Frank Herbert\r\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\":2}", JsonCompareMode.STRICT));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Emma, \"annotated\"", "Zoë\nAusten", true),
                        tuple("Dune", "Frank Herbert", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author\nDune,Frank Herbert", "\uFEFFtitle,author\nDune,Frank Herbert\n"})
    void importsWithoutFinalNewlineOrWithByteOrderMark(String body) throws Exception {
        importCsv(body).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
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
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsInvalidImportAsAWhole(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,   \n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nEmma,Jane,Austen\nDune,\n"
    })
    void rejectsImportWithMissingOrBlankValue(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableEntity());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nEmma,Zoë\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String body) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }

    private long createBook() throws Exception {
        return id(postJson("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}"));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrowAs(bookId, "Ann");
    }

    private ResultActions borrowAs(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long id(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
