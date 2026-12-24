package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
    void createsAndFetchesABook() throws Exception {
        long id = createdId(postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.available").value(true)));

        mvc.perform(get("/books/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune"));
    }

    @Test
    void listsBooks() throws Exception {
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(content().json("[]"));

        createBook("Dune");
        createBook("Emma");

        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[1].title").value("Emma"));
    }

    @Test
    void acceptsTitlesLongerThan255Characters() throws Exception {
        String title = "x".repeat(1000);

        postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"A\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "null",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Frank Herbert\"}",
            "{\"title\": \"  \", \"author\": \"Frank Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Frank Herbert\"}",
            ""
    })
    void rejectsInvalidBooks(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        postJson("/books/999999/loans", "{\"borrower\": \"Ann\"}").andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        long bookId = createBook("Dune");

        long loanId = createdId(borrow(bookId, "Ann")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false)));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));

        borrow(bookId, "Bob").andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));

        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());

        borrow(bookId, "Bob").andExpect(status().isCreated());
        // Returning the old loan again must not free the book that is now lent to Bob.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{\"borrower\": \"\"}", "{\"borrower\": \"   \"}", "{\"borrower\": null}", ""})
    void rejectsInvalidBorrowers(String body) throws Exception {
        long bookId = createBook("Dune");

        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentRequestsCannotBorrowTheSameBookTwice() throws Exception {
        long bookId = createBook("Dune");
        int requests = 8;
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(requests)) {
            List<Future<Integer>> results = IntStream.range(0, requests)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return borrow(bookId, "Reader " + i).andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();

            var statuses = new java.util.ArrayList<Integer>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        }
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void exportsAnEmptyLibraryAsHeaderOnly() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));
    }

    @Test
    void exportsBooksWithQuoting() throws Exception {
        long plain = createBook("Émile");
        long comma = createBook("Eats, Shoots");
        long quote = createBook("The \\\"Best\\\"");
        long newline = createBook("Two\\nLines");
        borrow(plain, "Ann").andExpect(status().isCreated());

        byte[] body = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(body, StandardCharsets.UTF_8)).isEqualTo("id,title,author,available\r\n"
                + plain + ",Émile,Someone,false\r\n"
                + comma + ",\"Eats, Shoots\",Someone,true\r\n"
                + quote + ",\"The \"\"Best\"\"\",Someone,true\r\n"
                + newline + ",\"Two\nLines\",Someone,true\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        String csv = "title,author\r\n"
                + "Émile,Rousseau\r\n"
                + "\"Eats, Shoots\",\"Lynne \"\"L\"\" Truss\"\r\n"
                + "\"Two\nLines\",Someone\r\n";

        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(3));

        mvc.perform(get("/books"))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("Émile"))
                .andExpect(jsonPath("$[0].available").value(true))
                .andExpect(jsonPath("$[1].title").value("Eats, Shoots"))
                .andExpect(jsonPath("$[1].author").value("Lynne \"L\" Truss"))
                .andExpect(jsonPath("$[2].title").value("Two\nLines"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"title,author\nDune,Herbert", "\uFEFFtitle,author\r\nDune,Herbert\r\n"})
    void importsWithOrWithoutTrailingNewlineAndByteOrderMark(String csv) throws Exception {
        importCsv(csv).andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importsNothingFromAHeaderOnlyFile() throws Exception {
        importCsv("title,author\n").andExpect(status().isCreated()).andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Herbert\n,Austen\n",
            "title,author\nDune,Herbert\nEmma,   \n",
            "title,author\nDune,Herbert\nEmma\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n"
    })
    void rejectsImportsWithMissingValuesWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());

        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n"
    })
    void rejectsMalformedImportsWithoutImportingAnything(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsUnreadableJson() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAnImportThatIsNotValidUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());

        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void refusesAFourthLoanUntilABookIsReturned() throws Exception {
        long first = createdId(borrow(createBook("One"), "Ann").andExpect(status().isCreated()));
        borrow(createBook("Two"), "Ann").andExpect(status().isCreated());
        borrow(createBook("Three"), "Ann").andExpect(status().isCreated());
        long fourth = createBook("Four");

        borrow(fourth, "Ann").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));

        mvc.perform(post("/loans/{id}/return", first)).andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(createBook("Five"), "Ann").andExpect(status().isConflict());
    }

    @Test
    void countsLoansPerBorrowerIgnoringCase() throws Exception {
        borrow(createBook("One"), "Émile").andExpect(status().isCreated());
        borrow(createBook("Two"), "ÉMILE").andExpect(status().isCreated());
        borrow(createBook("Three"), "émile")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.borrower").value("émile"));
        long fourth = createBook("Four");

        borrow(fourth, "éMiLe").andExpect(status().isConflict());
        borrow(fourth, "Bob").andExpect(status().isCreated());
    }

    @Test
    void concurrentRequestsCannotExceedTheLoanLimit() throws Exception {
        List<Long> bookIds = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) {
            bookIds.add(createBook("Book " + i));
        }
        var start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(bookIds.size())) {
            List<Future<Integer>> results = bookIds.stream()
                    .map(id -> executor.submit(() -> {
                        start.await();
                        return borrow(id, "Ann").andReturn().getResponse().getStatus();
                    }))
                    .toList();
            start.countDown();

            var statuses = new java.util.ArrayList<Integer>();
            for (var result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnly(201, 409).filteredOn(s -> s == 201).hasSize(3);
        }
        assertThat(loans.count()).isEqualTo(3);
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private long createBook(String title) throws Exception {
        return createdId(postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"Someone\"}")
                .andExpect(status().isCreated()));
    }

    private static long createdId(ResultActions result) throws Exception {
        Number id = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}
