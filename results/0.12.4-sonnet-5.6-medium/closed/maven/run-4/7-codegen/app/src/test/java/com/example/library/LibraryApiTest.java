package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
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
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        ResultActions created = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        long id = idOf(created);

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
        "{}",
        "{\"title\":\"Dune\"}",
        "{\"author\":\"Frank Herbert\"}",
        "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
        "{\"title\":\"Dune\",\"author\":\"\"}"
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();

        ResultActions borrowed = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ada\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(borrowed);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Bob\"}").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", ""})
    void rejectsMissingOrBlankBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ada\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsAndReturnsSucceedOnlyOnce() throws Exception {
        for (int round = 0; round < 20; round++) {
            long bookId = createBook();
            List<Integer> borrows = inParallel(() -> postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ada\"}")
                    .andReturn().getResponse().getStatus());
            assertThat(borrows).containsOnlyOnce(201).containsOnly(201, 409);

            long loanId = loans.findAll().stream().filter(l -> !l.isReturned()).findFirst().orElseThrow().getId();
            List<Integer> returns = inParallel(() -> mvc.perform(post("/loans/{id}/return", loanId))
                    .andReturn().getResponse().getStatus());
            assertThat(returns).containsOnlyOnce(200).containsOnly(200, 409);
        }
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        String title = "Say \"hi\",\nthen leave";
        books.save(new Book(title, "Zoë Brontë"));
        long borrowed = books.save(new Book("Dune, Part 1", "Herbert")).getId();
        postJson("/books/" + borrowed + "/loans", "{\"borrower\":\"Ada\"}").andExpect(status().isCreated());

        String exported = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(exported)
                .startsWith("id,title,author,available\r\n")
                .contains("\"Say \"\"hi\"\",\nthen leave\",Zoë Brontë,true")
                .contains("\"Dune, Part 1\",Herbert,false");
        List<CSVRecord> records = CSVFormat.DEFAULT.parse(new StringReader(exported)).getRecords();
        assertThat(records).hasSize(3);
        assertThat(records.get(1).get(1)).isEqualTo(title);
    }

    @Test
    void importsBooks() throws Exception {
        // Starts with a byte order mark, as written by Excel.
        String body = "\uFEFFtitle,author\r\nDune,Herbert\r\n\"Say \"\"hi\"\",\nthen leave\",Zoë Brontë\r\n";

        importCsv(body.getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Say \"hi\",\nthen leave"))
                .andExpect(jsonPath("$[1].author").value("Zoë Brontë"));
    }

    @Test
    void importsNothingFromAHeaderOnlyFile() throws Exception {
        importCsv("title,author\n".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "title,author\nDune,Herbert\n ,Nobody\n",
        "title,author\nDune,Herbert\nEmma,\n",
        "title,author\nDune,Herbert\n\nEmma,Austen\n",
        "title,author\nDune,Herbert\nEmma\n",
        "title,author\nDune,Herbert,extra\nEmma,\n"
    })
    void rejectsImportsWithMissingOrBlankValuesAsAWhole(String body) throws Exception {
        importCsv(body.getBytes(StandardCharsets.UTF_8)).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Dune,Herbert\n",
        "author,title\nHerbert,Dune\n",
        "title,author\nDune,Herbert\nEmma,Austen,1815\n",
        "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsMalformedImportsAsAWhole(String body) throws Exception {
        importCsv(body.getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        importCsv("title,author\nEmma,Brontë\n".getBytes(StandardCharsets.ISO_8859_1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(byte[] body) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv").content(body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "[]"})
    void rejectsMalformedJson(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        postJson("/books/" + createBook() + "/loans", body).andExpect(status().isBadRequest());
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        long first = idOf(borrow(createBook(), "Ada").andExpect(status().isCreated()));
        borrow(createBook(), "ADA").andExpect(status().isCreated());
        borrow(createBook(), "ada").andExpect(status().isCreated());

        long fourth = createBook();
        borrow(fourth, "aDa").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Ada").andExpect(status().isCreated());
        borrow(createBook(), "Ada").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsDoNotExceedTheLimit() throws Exception {
        for (int round = 0; round < 20; round++) {
            emptyLibrary();
            Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
            for (int i = 0; i < 8; i++) {
                bookIds.add(createBook());
            }
            List<Integer> statuses = inParallel(() -> borrow(bookIds.remove(), "Ada")
                    .andReturn().getResponse().getStatus());
            assertThat(statuses).filteredOn(s -> s == 201).hasSize(3);
            assertThat(statuses).filteredOn(s -> s == 409).hasSize(5);
        }
    }

    @Test
    void returnsExactlyTheContractFields() throws Exception {
        ResultActions created = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Herbert\"}");
        long bookId = idOf(created);
        String book = "{\"id\":" + bookId + ",\"title\":\"Dune\",\"author\":\"Herbert\",\"available\":%s}";
        created.andExpect(content().json(book.formatted(true), JsonCompareMode.STRICT));

        ResultActions borrowed = borrow(bookId, "Ada");
        long loanId = idOf(borrowed);
        String loan = "{\"id\":" + loanId + ",\"bookId\":" + bookId + ",\"borrower\":\"Ada\",\"returned\":%s}";
        borrowed.andExpect(content().json(loan.formatted(false), JsonCompareMode.STRICT));

        mvc.perform(get("/books/{id}", bookId))
                .andExpect(content().json(book.formatted(false), JsonCompareMode.STRICT));
        mvc.perform(get("/books"))
                .andExpect(content().json("[" + book.formatted(false) + "]", JsonCompareMode.STRICT));
        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(content().json(loan.formatted(true), JsonCompareMode.STRICT));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private static <T> List<T> inParallel(Callable<T> task) throws Exception {
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(threads)) {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}"));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        String json = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
