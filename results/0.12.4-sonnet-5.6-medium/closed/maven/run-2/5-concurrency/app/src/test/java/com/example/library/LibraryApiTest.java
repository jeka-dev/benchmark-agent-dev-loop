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
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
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
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        ResultActions created = postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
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
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \" \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            "null",
            ""
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();

        ResultActions borrowed = borrow(bookId, "Ada")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(borrowed);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId, "Bob").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        borrow(bookId, "Bob").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"  \"}", "{\"borrower\": null}", "null", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        borrow(999999, "Ada").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsLendAndReturnOnlyOnce() throws Exception {
        for (int round = 0; round < 20; round++) {
            long bookId = createBook();

            assertThat(race(() -> borrow(bookId, "Ada")))
                    .containsOnlyOnce(201)
                    .containsOnly(201, 409);

            long loanId = loans.findAll().stream()
                    .filter(loan -> !loan.isReturned())
                    .findFirst().orElseThrow().getId();

            assertThat(race(() -> mvc.perform(post("/loans/{id}/return", loanId))))
                    .containsOnlyOnce(200)
                    .containsOnly(200, 409);
        }
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        long first = idOf(borrow(createBook(), "Émile").andExpect(status().isCreated()));
        borrow(createBook(), "émile").andExpect(status().isCreated());
        borrow(createBook(), "ÉMILE").andExpect(status().isCreated());
        long fourth = createBook();

        borrow(fourth, "éMILE").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Ada").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Émile").andExpect(status().isCreated());
        borrow(createBook(), "Émile").andExpect(status().isConflict());
    }

    @Test
    void concurrentLoansDoNotExceedTheBorrowerLimit() throws Exception {
        for (int round = 0; round < 20; round++) {
            String borrower = "reader" + round;
            var bookIds = new ConcurrentLinkedQueue<Long>();
            for (int i = 0; i < 8; i++) {
                bookIds.add(createBook());
            }

            assertThat(race(() -> borrow(bookIds.remove(), borrower)))
                    .containsOnly(201, 409)
                    .filteredOn(status -> status == 201).hasSize(3);
        }
    }

    @Test
    void exportsAnEmptyLibraryAsHeaderOnly() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        Book plain = books.save(new Book("Émile", "Rousseau"));
        Book special = books.save(new Book("Say \"hi\", twice", "Line one\nLine two"));
        borrow(plain.getId(), "Ada");

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo(
                "id,title,author,available\r\n"
                        + plain.getId() + ",Émile,Rousseau,false\r\n"
                        + special.getId() + ",\"Say \"\"hi\"\", twice\",\"Line one\nLine two\",true\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n"})
    void importsBooks(String eol) throws Exception {
        String csv = String.join(eol,
                "title,author",
                "Émile,Rousseau",
                "\"Say \"\"hi\"\", twice\",\"Line one\nLine two\"",
                "");

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Émile", "Rousseau", true),
                        tuple("Say \"hi\", twice", "Line one\nLine two", true));
    }

    @Test
    void importsFileWithByteOrderMark() throws Exception {
        importCsv("\uFEFFtitle,author\nDune,Frank Herbert")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        importCsv("title,author\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Em\"ma,Jane Austen\n"
    })
    void rejectsInvalidImportsWithoutSavingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n ,Nobody\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsImportsWithMissingValuesWithoutSavingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void reportsBlankValueInImportEvenAfterAnOverlongOne() throws Exception {
        importCsv("title,author\n" + "x".repeat(256) + ",A\nEmma,\n")
                .andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongValueInImport() throws Exception {
        importCsv("title,author\nDune,Frank Herbert\n" + "x".repeat(256) + ",A\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotCsvContentType() throws Exception {
        postJson("/books/import", "{}").andExpect(status().isUnsupportedMediaType());
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private interface Request {
        ResultActions send() throws Exception;
    }

    /** Sends a request from several threads at once and returns the statuses. */
    private List<Integer> race(Request request) throws Exception {
        int threads = 8;
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(threads)) {
            List<Future<Integer>> results = IntStream.range(0, threads)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return request.send().andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();
            var statuses = new java.util.ArrayList<Integer>();
            for (var result : results) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}"""));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
