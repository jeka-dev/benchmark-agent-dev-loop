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
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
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
    void createsGetsAndListsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        long id = idOf(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true)));

        mvc.perform(get("/books/{id}", id)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Dune"));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Frank Herbert\"}",
            "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"Frank Herbert\"}",
            "null",
            ""
    })
    void rejectsBooksWithMissingValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "a".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/{id}", 999999)).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();
        String loanUrl = "/books/" + bookId + "/loans";

        long loanId = idOf(postJson(loanUrl, "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false)));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson(loanUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        postJson(loanUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
        // Returning the old loan again must not free the book held by the new one.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();
        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/{id}/return", 999999)).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook();
        Callable<Integer> borrow = () -> postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andReturn().getResponse().getStatus();

        List<Integer> statuses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> result : pool.invokeAll(java.util.Collections.nCopies(8, borrow))) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        long first = idOf(borrow(createBook(), "Ann").andExpect(status().isCreated()));
        borrow(createBook(), "ANN").andExpect(status().isCreated());
        borrow(createBook(), "ann").andExpect(status().isCreated());

        long fourth = createBook();
        borrow(fourth, "aNn").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        assertThat(loans.count()).isEqualTo(3);
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(createBook(), "Ann").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsRespectTheLoanLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            long bookId = createBook();
            String borrower = i % 2 == 0 ? "Ann" : "ANN";
            requests.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(12)) {
            for (Future<Integer> result : pool.invokeAll(requests)) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
        assertThat(books.findAll()).filteredOn(book -> !book.isAvailable()).hasSize(3);
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithQuotingInUtf8() throws Exception {
        Book plain = books.save(new Book("Émile", "Rousseau"));
        Book tricky = books.save(new Book("Say \"hi\", twice", "Line\nBreak"));
        postJson("/books/" + tricky.getId() + "/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isCreated());

        byte[] body = mvc.perform(get("/books/export")).andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo("id,title,author,available\r\n"
                + plain.getId() + ",Émile,Rousseau,true\r\n"
                + tricky.getId() + ",\"Say \"\"hi\"\", twice\",\"Line\nBreak\",false\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = String.join(eol, "title,author", "Émile,Rousseau", "\"Say \"\"hi\"\", twice\",\"Line\nBreak\"") + eol;

        postCsv(csv.getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(tuple("Émile", "Rousseau", true), tuple("Say \"hi\", twice", "Line\nBreak", true));
    }

    @Test
    void importsFileStartingWithByteOrderMark() throws Exception {
        postCsv("\uFEFFtitle,author\nDune,Herbert".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        postCsv("title,author\n".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Herbert\n,Nobody\n",
            "title,author\nDune,Herbert\nUntitled,\"  \"\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nonly-one-value\n",
            "title,author\na,b,c\n,Nobody\n"
    })
    void rejectsImportWithMissingValuesWithoutImportingAnything(String csv) throws Exception {
        postCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\na,b,c\n",
            "title,author\nDune,Herbert\n\"unterminated,x\n"
    })
    void rejectsInvalidImportWithoutImportingAnything(String csv) throws Exception {
        postCsv(csv.getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        postCsv("title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongValueInImport() throws Exception {
        postCsv(("title,author\nDune,Herbert\n" + "a".repeat(256) + ",b\n").getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions postCsv(byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated()));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
