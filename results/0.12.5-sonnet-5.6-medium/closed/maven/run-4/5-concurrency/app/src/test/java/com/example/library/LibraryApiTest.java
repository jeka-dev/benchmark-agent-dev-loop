package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        ResultActions created = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        long id = id(created);
        String expected = """
                {"id": %d, "title": "Dune", "author": "Frank Herbert", "available": true}""".formatted(id);
        created.andExpect(content().json(expected, JsonCompareMode.STRICT));
        mvc.perform(get("/books/{id}", id)).andExpect(content().json(expected, JsonCompareMode.STRICT));
        mvc.perform(get("/books")).andExpect(content().json("[" + expected + "]", JsonCompareMode.STRICT));

        mvc.perform(get("/books/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}"
    })
    void rejectsBooksWithMissingOrBlankValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422));
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void rejectsUnreadableBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"a\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\": \"Ann\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = newBook();

        ResultActions loan = postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = id(loan);
        String expected = """
                {"id": %d, "bookId": %d, "borrower": "Ann", "returned": %s}""";
        loan.andExpect(content().json(expected.formatted(loanId, bookId, false), JsonCompareMode.STRICT));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(content().json(expected.formatted(loanId, bookId, true), JsonCompareMode.STRICT));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Bob\"}").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}", "{\"borrower\": null}"})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = newBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void concurrentRequestsBorrowAndReturnOnlyOnce() throws Exception {
        for (int round = 0; round < 20; round++) {
            long bookId = newBook();
            assertThat(race(() -> postJson("/books/" + bookId + "/loans", "{\"borrower\": \"Ann\"}")
                    .andReturn().getResponse().getStatus()))
                    .containsOnlyOnce(201).containsOnly(201, 409);

            long loanId = loans.findAll().getLast().getId();
            assertThat(race(() -> mvc.perform(post("/loans/{id}/return", loanId))
                    .andReturn().getResponse().getStatus()))
                    .containsOnlyOnce(200).containsOnly(200, 409);
        }
    }

    @Test
    void exportsEmptyLibraryAsHeaderOnly() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book first = books.save(new Book("Emma, \"annotated\"", "Jane\nAusten"));
        Book second = new Book("Les Misérables", "Victor Hugo");
        second.markBorrowed();
        books.save(second);

        byte[] body = mvc.perform(get("/books/export")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo(
                "id,title,author,available\r\n"
                        + first.getId() + ",\"Emma, \"\"annotated\"\"\",\"Jane\nAusten\",true\r\n"
                        + second.getId() + ",Les Misérables,Victor Hugo,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("\uFEFFtitle,author\r\n\"Emma, \"\"annotated\"\"\",\"Jane\nAusten\"\r\nLes Misérables,Victor Hugo\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Emma, \"annotated\"", "Jane\nAusten", true),
                        tuple("Les Misérables", "Victor Hugo", true));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\nEmma\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank,Herbert\nEmma,\n"
    })
    void rejectsImportWithMissingOrBlankValuesAsAWhole(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane,Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void rejectsMalformedImportAsAWhole(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nLes Misérables,Victor Hugo\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
void limitsEachBorrowerToThreeBooksIgnoringCase() throws Exception {
    long first = id(borrow(newBook(), "Zoë").andExpect(status().isCreated()));
    borrow(newBook(), "ZOË").andExpect(status().isCreated());
    borrow(newBook(), "zoë").andExpect(status().isCreated());

    long fourth = newBook();
    borrow(fourth, "zOË").andExpect(status().isConflict());
    mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
    borrow(newBook(), "Bob").andExpect(status().isCreated());

    mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
    borrow(fourth, "zoë").andExpect(status().isCreated());
    borrow(newBook(), "Zoë").andExpect(status().isConflict());
}

@Test
void concurrentLoansCannotExceedTheLimit() throws Exception {
    for (int round = 0; round < 20; round++) {
        Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(newBook());
        }
        String borrower = "reader" + round;

        assertThat(race(() -> borrow(bookIds.remove(), borrower).andReturn().getResponse().getStatus()))
                .containsOnly(201, 409)
                .filteredOn(code -> code == 201).hasSize(3);
    }
}

private ResultActions borrow(long bookId, String borrower) throws Exception {
    return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
}

private List<Integer> race(Callable<Integer> request) throws Exception {
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(threads)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
            return statuses;
        }
    }

    private long newBook() throws Exception {
        return id(postJson("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}"));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long id(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
