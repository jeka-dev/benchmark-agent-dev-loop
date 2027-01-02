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
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class LibraryApiTest {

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
    void createsListsAndFetchesBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        long id = createBook();

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true));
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
            "",
            "null"
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "a".repeat(256) + "\",\"author\":\"x\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook();

        String loan = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        long loanId = JsonPath.<Number>read(loan, "$.id").longValue();

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        borrow(bookId).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":null}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", "", "null"})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook();

        List<Integer> statuses = concurrently(() -> borrow(bookId).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void concurrentReturnsSucceedOnlyOnce() throws Exception {
        String loan = borrow(createBook()).andReturn().getResponse().getContentAsString();
        long loanId = JsonPath.<Number>read(loan, "$.id").longValue();

        List<Integer> statuses = concurrently(
                () -> mvc.perform(post("/loans/{id}/return", loanId)).andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnlyOnce(200).containsOnly(200, 409);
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
        Book awkward = new Book("Say \"hi\", twice", "Line\nBreak");
        awkward.markBorrowed();
        books.save(awkward);

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo(
                "id,title,author,available\r\n"
                        + plain.getId() + ",Émile,Rousseau,true\r\n"
                        + awkward.getId() + ",\"Say \"\"hi\"\", twice\",\"Line\nBreak\",false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        importCsv("title,author\r\nÉmile,Rousseau\r\n\"Say \"\"hi\"\", twice\",\"Line\nBreak\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Émile", "Rousseau", true),
                        tuple("Say \"hi\", twice", "Line\nBreak", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert",
            "\uFEFFtitle,author\nDune,Herbert\n"
    })
    void importsWithoutTrailingNewlineOrWithByteOrderMark(String body) throws Exception {
        importCsv(body)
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
            "\n",
            "title,author\nDune,Herbert\n,Nobody\n",
            "title,author\nDune,Herbert\nEmma,   \n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n"
    })
    void rejectsImportsWithMissingValuesEntirely(String body) throws Exception {
        importCsv(body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,1815\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "title,author\nDune,Herbert\n\"Emma\"x,Austen\n"
    })
    void rejectsMalformedImportsEntirely(String body) throws Exception {
        importCsv(body).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportWithOverlongValue() throws Exception {
        importCsv("title,author\nDune,Herbert\n" + "a".repeat(256) + ",x\n").andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void limitsABorrowerToThreeLoansIgnoringCase() throws Exception {
        String first = borrow(createBook(), "Ann").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        borrow(createBook(), "ANN").andExpect(status().isCreated());
        borrow(createBook(), "ann").andExpect(status().isCreated());
        long fourth = createBook();

        borrow(fourth, "aNn").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", JsonPath.<Number>read(first, "$.id").longValue()))
                .andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(createBook(), "Ann").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsDoNotExceedTheLimit() throws Exception {
        Queue<Long> bookIds = new ConcurrentLinkedQueue<>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook());
        }

        List<Integer> statuses = concurrently(
                () -> borrow(bookIds.remove(), "Ann").andReturn().getResponse().getStatus());

        assertThat(statuses).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void rejectsImportThatIsNotValidUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/books/import").contentType("text/csv;charset=ISO-8859-1").content(latin1))
                .andExpect(status().isCreated());

        assertThat(books.findAll()).extracting(Book::getTitle).containsExactly("Émile");
    }

    private ResultActions importCsv(String body) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }

    private List<Integer> concurrently(Callable<Integer> request) throws Exception {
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
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private long createBook() throws Exception {
        String body = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Ann");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
