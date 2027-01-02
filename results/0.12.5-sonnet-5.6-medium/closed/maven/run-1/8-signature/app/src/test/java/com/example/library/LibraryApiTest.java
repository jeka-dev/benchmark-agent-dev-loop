package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.library.book.Book;
import com.example.library.book.BookRepository;
import com.example.library.loan.LoanRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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

        int id = id(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true)));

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
            "{\"title\":\"Dune\"}",
            "{\"author\":\"Frank Herbert\"}",
            "{\"title\":\" \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"Frank Herbert\"}",
            ""
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        postJson("/books", "{\"title\":\"" + "x".repeat(256) + "\",\"author\":\"A\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void responsesHaveExactlyTheContractFields() throws Exception {
        int bookId = createBook();
        String book = "{\"id\":" + bookId + ",\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"available\":true}";
        mvc.perform(get("/books/{id}", bookId)).andExpect(content().json(book, JsonCompareMode.STRICT));
        mvc.perform(get("/books")).andExpect(content().json("[" + book + "]", JsonCompareMode.STRICT));

        var borrowed = borrow(bookId, "Ann");
        int loanId = id(borrowed);
        String loan = "{\"id\":" + loanId + ",\"bookId\":" + bookId + ",\"borrower\":\"Ann\",\"returned\":";
        borrowed.andExpect(content().json(loan + "false}", JsonCompareMode.STRICT));
        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(content().json(loan + "true}", JsonCompareMode.STRICT));
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        int bookId = createBook();

        int loanId = id(postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false)));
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
    @ValueSource(strings = {"{}", "{\"borrower\":\"\"}", "{\"borrower\":\"  \"}", "{\"borrower\":null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        int bookId = createBook();

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        int bookId = createBook();
        Callable<Integer> attempt = () -> borrow(bookId, "Ann").andReturn().getResponse().getStatus();

        var statuses = concurrently(Collections.nCopies(8, attempt));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"title\":", "[]"})
    void rejectsUnreadableJson(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        int firstLoan = id(borrow(createBook(), "Zoë").andExpect(status().isCreated()));
        borrow(createBook(), "ZOË").andExpect(status().isCreated());
        borrow(createBook(), "zoë").andExpect(status().isCreated());
        int fourth = createBook();

        borrow(fourth, "zOË").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        assertThat(loans.count()).isEqualTo(3);

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Zoë").andExpect(status().isCreated());
        borrow(createBook(), "Zoë").andExpect(status().isConflict());
        borrow(createBook(), "Bob").andExpect(status().isCreated());
    }

    @Test
    void concurrentBorrowsCannotExceedTheLimit() throws Exception {
        var bookIds = new ArrayList<Integer>();
        for (int i = 0; i < 8; i++) {
            bookIds.add(createBook());
        }

        var statuses = concurrently(bookIds.stream()
                .<Callable<Integer>>map(bookId -> () -> borrow(bookId, "Ann").andReturn().getResponse().getStatus())
                .toList());

        assertThat(statuses).containsOnly(201, 409).filteredOn(code -> code == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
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
        Book comma = books.save(new Book("Eats, Shoots", "Lynne Truss"));
        Book quote = books.save(new Book("The \"Best\"", "Zoë"));
        Book lineBreak = new Book("Two\nLines", "B");
        lineBreak.markBorrowed();
        books.save(lineBreak);

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo(
                "id,title,author,available\r\n"
                        + comma.getId() + ",\"Eats, Shoots\",Lynne Truss,true\r\n"
                        + quote.getId() + ",\"The \"\"Best\"\"\",Zoë,true\r\n"
                        + lineBreak.getId() + ",\"Two\nLines\",B,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        postCsv("title,author\r\n\"Eats, Shoots\",Lynne Truss\r\n\"The \"\"Best\"\"\",Zoë\r\n\"Two\nLines\",B\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(3));

        assertThat(books.findAll(Sort.by("id")))
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactly(
                        tuple("Eats, Shoots", "Lynne Truss", true),
                        tuple("The \"Best\"", "Zoë", true),
                        tuple("Two\nLines", "B", true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author\nDune,Herbert", "\uFEFFtitle,author\nDune,Herbert\n\n"})
    void importToleratesByteOrderMarkAndTrailingLines(String body) throws Exception {
        postCsv(body).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        postCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "\uFEFF",
            "title,author\nDune,Herbert\n ,Nobody\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n,\n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nDune,Herbert\n,Austen,extra\n",
            "title,author\nDune,Herbert,extra\nEmma,\n"
    })
    void rejectsImportWithMissingValues(String body) throws Exception {
        postCsv(body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "title,author\nDune,Herbert\n\"Emma\"x,Austen\n"
    })
    void rejectsMalformedImport(String body) throws Exception {
        postCsv(body).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsOverlongValueInImport() throws Exception {
        postCsv("title,author\nDune,Herbert\n" + "x".repeat(256) + ",A\n").andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nEmma,Zoë\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions postCsv(String body) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(body.getBytes(StandardCharsets.UTF_8)));
    }

    /** Runs the requests at the same moment, one thread each, and returns their results. */
    private static List<Integer> concurrently(List<Callable<Integer>> requests) throws Exception {
        var start = new CountDownLatch(1);
        var results = new ArrayList<Integer>();
        try (var executor = Executors.newFixedThreadPool(requests.size())) {
            var futures = new ArrayList<Future<Integer>>();
            for (var request : requests) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            for (var future : futures) {
                results.add(future.get());
            }
        }
        return results;
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private int createBook() throws Exception {
        return id(postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated()));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static int id(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
