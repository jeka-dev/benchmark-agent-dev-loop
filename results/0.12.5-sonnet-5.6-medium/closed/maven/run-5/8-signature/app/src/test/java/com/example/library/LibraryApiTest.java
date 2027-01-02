package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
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
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        long id = createBook();

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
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
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsUnreadableJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookAndLoanAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long id = createBook();

        postJson("/books/" + id + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", id)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();

        String body = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        long loanId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @Test
    void limitsBorrowerToThreeBooksIgnoringCase() throws Exception {
        long first = idOf(borrow(createBook(), "Ann").andExpect(status().isCreated()));
        borrow(createBook(), "ANN").andExpect(status().isCreated());
        borrow(createBook(), "ann").andExpect(status().isCreated());
        long fourth = createBook();

        borrow(fourth, "aNn").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(createBook(), "Ann").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsDoNotExceedTheLimit() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            ids.add(createBook());
        }

        List<Integer> statuses = concurrently(ids.stream()
                .map(id -> (Callable<Integer>) () -> postJson("/books/" + id + "/loans", "{\"borrower\":\"Ann\"}")
                        .andReturn().getResponse().getStatus())
                .toList());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(9);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook();
        Callable<Integer> borrow = () -> postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andReturn().getResponse().getStatus();

        List<Integer> statuses = concurrently(Collections.nCopies(8, borrow));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isOne();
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
        Book plain = books.save(new Book("Dune", "Frank Herbert"));
        Book special = books.save(new Book("Say \"hi\", then\nleave", "Zoë Ñúñez"));
        postJson("/books/" + plain.getId() + "/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isCreated());

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo("id,title,author,available\r\n"
                + plain.getId() + ",Dune,Frank Herbert,false\r\n"
                + special.getId() + ",\"Say \"\"hi\"\", then\nleave\",Zoë Ñúñez,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        postCsv("title,author\r\nDune,Frank Herbert\r\n\"Say \"\"hi\"\", then\nleave\",Zoë Ñúñez\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Dune", "Frank Herbert", true),
                        tuple("Say \"hi\", then\nleave", "Zoë Ñúñez", true));
    }

    @Test
    void importsFileWithByteOrderMarkAndNoFinalNewline() throws Exception {
        postCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        postCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsInvalidImportAndImportsNothing(String body) throws Exception {
        postCsv(body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,  \n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nDune,Frank Herbert,extra\nEmma,\n"
    })
    void rejectsImportWithMissingOrBlankValueAndImportsNothing(String body) throws Exception {
        postCsv(body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nEmma,Zoë\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportWithOtherContentType() throws Exception {
        postJson("/books/import", "{}").andExpect(status().isUnsupportedMediaType());
    }

    private ResultActions postCsv(String body) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }

    /** Runs the requests in parallel, released together, and returns their results. */
    private static List<Integer> concurrently(List<Callable<Integer>> requests) throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (var request : requests) {
                results.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (var result : results) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    private long createBook() throws Exception {
        String body = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private static long idOf(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
