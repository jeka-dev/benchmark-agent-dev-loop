package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
// Each test starts with an empty library.
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class LibraryApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void libraryIsEmptyAtStartup() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createsGetsAndListsBooks() throws Exception {
        ResultActions created = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        long id = idOf(created);

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"author\":\"A\"}",
            "{\"title\":\"T\"}",
            "{\"title\":\"  \",\"author\":\"A\"}",
            "{\"title\":\"T\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"A\"}",
            "{}",
            "null",
            ""
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @Test
    void rejectsMalformedOrTooLongBookWithBadRequest() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books", "{\"title\":\"" + "a".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
        // A blank value wins over another problem in the same request.
        postJson("/books", "{\"title\":\"" + "a".repeat(256) + "\",\"author\":\"\"}")
                .andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999")).andExpect(status().isNotFound());
        postJson("/books/999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();
        String loansUrl = "/books/" + bookId + "/loans";

        ResultActions borrowed = postJson(loansUrl, "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(borrowed);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson(loansUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        // The book can be borrowed again, and the old loan stays returned.
        postJson(loansUrl, "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void borrowerCanHaveAtMostThreeBooksIgnoringCase() throws Exception {
        long first = idOf(borrow(createBook(), "Ann").andExpect(status().isCreated()));
        borrow(createBook(), "ANN").andExpect(status().isCreated());
        borrow(createBook(), "ann").andExpect(status().isCreated());
        long fourth = createBook();

        borrow(fourth, "aNN").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        // The limit is per borrower.
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(createBook(), "Ann").andExpect(status().isConflict());
    }

    @Test
    void concurrentRequestsCannotExceedTheLoanLimit() throws Exception {
        List<Long> bookIds = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            bookIds.add(createBook());
        }
        CountDownLatch start = new CountDownLatch(1);

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(bookIds.size())) {
            List<Future<Integer>> results = new ArrayList<>();
            for (long bookId : bookIds) {
                results.add(executor.submit(() -> {
                    start.await();
                    return borrow(bookId, "Ann").andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(3);
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    @Test
    void returningUnknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsCannotBorrowTheSameBookTwice() throws Exception {
        String loansUrl = "/books/" + createBook() + "/loans";
        int requests = 8;
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> borrow = () -> {
            start.await();
            return postJson(loansUrl, "{\"borrower\":\"Ann\"}").andReturn().getResponse().getStatus();
        };

        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                results.add(executor.submit(borrow));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
    }

    @Test
    void exportsOnlyTheHeaderWhenLibraryIsEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithCsvQuoting() throws Exception {
        postJson("/books", "{\"title\":\"Eats, Shoots\",\"author\":\"Lynne \\\"L\\\" Truss\"}");
        postJson("/books", "{\"title\":\"Two\\nLines\",\"author\":\"Émile Zola\"}");
        postJson("/books/1/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isCreated());

        String exported = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(exported).isEqualTo("id,title,author,available\r\n"
                + "1,\"Eats, Shoots\",\"Lynne \"\"L\"\" Truss\",false\r\n"
                + "2,\"Two\nLines\",Émile Zola,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        postCsv("title,author\r\n\"Eats, Shoots\",\"Lynne \"\"L\"\" Truss\"\r\n\"Two\nLines\",Émile Zola\r\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\":2}"));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Eats, Shoots"))
                .andExpect(jsonPath("$[0].author").value("Lynne \"L\" Truss"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Two\nLines"))
                .andExpect(jsonPath("$[1].author").value("Émile Zola"));
    }

    @Test
    void importsFileWithByteOrderMarkAndNoFinalNewline() throws Exception {
        postCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\":1}"));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        postCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"imported\":0}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsImportWithMissingOrBlankValuesWithoutImportingAnything(String body) throws Exception {
        postCsv(body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n"
    })
    void rejectsInvalidImportWithoutImportingAnything(String body) throws Exception {
        postCsv(body).andExpect(status().isBadRequest());
        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    @Test
    void rejectsImportThatIsTooLongOrNotUtf8() throws Exception {
        postCsv("title,author\nDune," + "a".repeat(256) + "\n").andExpect(status().isBadRequest());
        mvc.perform(post("/books/import").contentType("text/csv")
                        .content("title,author\nDune,Émile\n".getBytes(StandardCharsets.ISO_8859_1)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/books")).andExpect(content().json("[]"));
    }

    private ResultActions postCsv(String body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body.getBytes(StandardCharsets.UTF_8)));
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}")
                .andExpect(status().isCreated()));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
