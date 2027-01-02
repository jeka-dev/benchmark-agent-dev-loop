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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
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
    void createsListsAndGetsBooks() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        int id = createBook();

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
            "{\"title\":\"  \",\"author\":\"Frank Herbert\"}",
            "{\"title\":\"Dune\",\"author\":\"\"}",
            "{\"title\":null,\"author\":\"Frank Herbert\"}",
            ""
    })
    void rejectsBookWithMissingOrBlankValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        int id = createBook();

        postJson("/books", "not json").andExpect(status().isBadRequest());
        postJson("/books/" + id + "/loans", "not json").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\":null}", "{\"borrower\":\"  \"}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        int id = createBook();

        postJson("/books/" + id + "/loans", body).andExpect(status().isUnprocessableContent());

        mvc.perform(get("/books/{id}", id)).andExpect(jsonPath("$.available").value(true));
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

        String loan = postJson("/books/" + bookId + "/loans", "{\"borrower\":\"Ann\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        int loanId = JsonPath.read(loan, "$.id");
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
        // Returning the old loan again must not free the book that Bob now has.
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        int bookId = createBook();
        Callable<Integer> borrow = () -> borrow(bookId, "Ann").andReturn().getResponse().getStatus();

        List<Integer> statuses = concurrently(Collections.nCopies(8, borrow));

        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    @Test
    void limitsABorrowerToThreeBooksIgnoringCase() throws Exception {
        int first = createBook();
        String loan = borrow(first, "Ann").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        borrow(createBook(), "ANN").andExpect(status().isCreated());
        borrow(createBook(), "ann").andExpect(status().isCreated());
        int fourth = createBook();

        borrow(fourth, "aNN").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        assertThat(loans.count()).isEqualTo(3);
        // The limit does not hide an unknown book, and does not affect other borrowers.
        borrow(999999, "Ann").andExpect(status().isNotFound());
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", JsonPath.<Integer>read(loan, "$.id")))
                .andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(first, "Ann").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsByOneBorrowerRespectTheLimit() throws Exception {
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            int id = createBook();
            tasks.add(() -> borrow(id, "Ann").andReturn().getResponse().getStatus());
        }

        List<Integer> statuses = concurrently(tasks);

        assertThat(statuses).containsOnly(201, 409).filteredOn(code -> code == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
        assertThat(books.findAll()).filteredOn(Book::isAvailable).hasSize(5);
    }

    @Test
    void exportsOnlyTheHeaderWhenEmpty() throws Exception {
        assertThat(export()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingInUtf8() throws Exception {
        Book plain = books.save(new Book("Émile", "Rousseau"));
        Book special = books.save(new Book("Say \"hi\", twice", "Line\nBreak"));
        postJson("/books/" + plain.getId() + "/loans", "{\"borrower\":\"Ann\"}").andExpect(status().isCreated());

        assertThat(export()).isEqualTo("id,title,author,available\r\n"
                + plain.getId() + ",Émile,Rousseau,false\r\n"
                + special.getId() + ",\"Say \"\"hi\"\", twice\",\"Line\nBreak\",true\r\n");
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
    @ValueSource(strings = {"title,author", "title,author\n", "\uFEFFtitle,author\n"})
    void importsNothingFromAHeaderAlone(String csv) throws Exception {
        importCsv(csv)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void rejectsInvalidImportAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "title,author\nDune,Frank Herbert\n  ,Someone\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsImportWithMissingOrBlankValueAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);

        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private String export() throws Exception {
        return mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import").contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    /** Runs the tasks at the same moment, one thread each. */
    private static List<Integer> concurrently(List<Callable<Integer>> tasks) throws Exception {
        var start = new CyclicBarrier(tasks.size());
        List<Callable<Integer>> synchronizedTasks = tasks.stream().<Callable<Integer>>map(task -> () -> {
            start.await();
            return task.call();
        }).toList();

        try (var pool = Executors.newFixedThreadPool(tasks.size())) {
            List<Integer> results = new ArrayList<>();
            for (var result : pool.invokeAll(synchronizedTasks)) {
                results.add(result.get());
            }
            return results;
        }
    }

    private ResultActions borrow(int bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\":\"" + borrower + "\"}");
    }

    private int createBook() throws Exception {
        String book = postJson("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(book, "$.id");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
