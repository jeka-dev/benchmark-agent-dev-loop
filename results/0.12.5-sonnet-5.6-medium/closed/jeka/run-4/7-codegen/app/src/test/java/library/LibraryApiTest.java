package library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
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
import java.util.concurrent.ExecutorService;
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
        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        long id = createBook();

        mvc.perform(get("/books/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Herbert"))
                .andExpect(jsonPath("$.available").value(true));
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"Dune\"}",
            "{\"author\": \"Herbert\"}",
            "{\"title\": \" \", \"author\": \"Herbert\"}",
            "{\"title\": \"Dune\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"Herbert\"}"})
    void rejectsMissingOrBlankBookValue(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsUnreadableBook() throws Exception {
        postJson("/books", "not json").andExpect(status().isBadRequest());
    }

    @Test
    void blankValuePrevailsOverTooLongValue() throws Exception {
        postJson("/books", "{\"title\": \"" + "a".repeat(256) + "\", \"author\": \"\"}")
                .andExpect(status().isUnprocessableContent());
        importCsv("title,author\n" + "a".repeat(256) + ",x\nDune,\n")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void rejectsTooLongTitle() throws Exception {
        postJson("/books", "{\"title\": \"" + "a".repeat(256) + "\", \"author\": \"x\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();

        String json = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ann"))
                .andExpect(jsonPath("$.returned").value(false))
                .andReturn().getResponse().getContentAsString();
        long loanId = JsonPath.<Number>read(json, "$.id").longValue();
        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/" + loanId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));
        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/" + loanId + "/return")).andExpect(status().isConflict());

        borrow(bookId).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"  \"}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        long bookId = createBook();
        postJson("/books/" + bookId + "/loans", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/" + bookId)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void limitsBorrowerToThreeLoansIgnoringCase() throws Exception {
        String first = borrow(createBook(), "Ann").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        borrow(createBook(), "ANN").andExpect(status().isCreated());
        borrow(createBook(), "ann").andExpect(status().isCreated());

        long fourth = createBook();
        borrow(fourth, "aNn").andExpect(status().isConflict());
        mvc.perform(get("/books/" + fourth)).andExpect(jsonPath("$.available").value(true));
        assertThat(loans.count()).isEqualTo(3);
        // The limit is per borrower
        borrow(createBook(), "Bob").andExpect(status().isCreated());

        mvc.perform(post("/loans/" + JsonPath.<Number>read(first, "$.id") + "/return"))
                .andExpect(status().isOk());
        borrow(fourth, "Ann").andExpect(status().isCreated());
        borrow(createBook(), "Ann").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsDoNotExceedTheLimit() throws Exception {
        List<Callable<Integer>> attempts = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            long bookId = createBook();
            String borrower = i % 2 == 0 ? "Ann" : "ANN";
            attempts.add(() -> borrow(bookId, borrower).andReturn().getResponse().getStatus());
        }

        assertThat(runTogether(attempts)).containsOnly(201, 409).filteredOn(status -> status == 201).hasSize(3);
        assertThat(loans.count()).isEqualTo(3);
    }

    @Test
    void unknownIdsGive404() throws Exception {
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
        borrow(999999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/999999/return")).andExpect(status().isNotFound());
    }

    @Test
    void concurrentBorrowsCreateOnlyOneLoan() throws Exception {
        long bookId = createBook();
        Callable<Integer> attempt = () -> borrow(bookId).andReturn().getResponse().getStatus();

        assertThat(runTogether(Collections.nCopies(8, attempt))).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(loans.count()).isEqualTo(1);
    }

    /** Runs the calls in parallel, starting them at the same time. */
    private static List<Integer> runTogether(List<Callable<Integer>> calls) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(calls.size())) {
            List<Future<Integer>> results = calls.stream()
                    .map(call -> executor.submit(() -> {
                        start.await();
                        return call.call();
                    }))
                    .toList();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            return statuses;
        }
    }

    @Test
    void exportsBooksAsCsv() throws Exception {
        mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().string("id,title,author,available\r\n"));

        Book plain = books.save(new Book("Émile", "Rousseau"));
        Book quoted = books.save(new Book("Yes, \"No\"", "Two\nLines"));
        borrow(quoted.getId()).andExpect(status().isCreated());

        byte[] csv = mvc.perform(get("/books/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(new String(csv, StandardCharsets.UTF_8)).isEqualTo(
                "id,title,author,available\r\n"
                        + plain.getId() + ",Émile,Rousseau,true\r\n"
                        + quoted.getId() + ",\"Yes, \"\"No\"\"\",\"Two\nLines\",false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        // Starts with a byte order mark, as files saved by Excel do
        importCsv("\uFEFFtitle,author\r\nÉmile,Rousseau\r\n\"Yes, \"\"No\"\"\",\"Two\nLines\"\r\n")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imported").value(2));

        assertThat(books.findAll())
                .extracting(Book::getTitle, Book::getAuthor, Book::isAvailable)
                .containsExactlyInAnyOrder(
                        tuple("Émile", "Rousseau", true),
                        tuple("Yes, \"No\"", "Two\nLines", true));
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
            "Dune,Herbert\n",
            "author,title\nHerbert,Dune\n",
            "title,author\nDune,Herbert\nEmma,Austen,extra\n",
            "title,author\nDune,Herbert\n\"Emma,Austen\n",
            "title,author\nDune,Herbert\n\"Em\"ma,Austen\n"})
    void rejectsInvalidImportAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Herbert\n ,Nobody\n",
            "title,author\nDune,Herbert\nEmma,\n",
            "title,author\nDune,Herbert\n\nEmma,Austen\n",
            "title,author\nDune,Herbert\nEmma\n"})
    void rejectsImportWithMissingOrBlankValueAsAWhole(String csv) throws Exception {
        importCsv(csv).andExpect(status().isUnprocessableContent());
        assertThat(books.count()).isZero();
    }

    @Test
    void rejectsImportThatIsNotUtf8OrTooLong() throws Exception {
        byte[] latin1 = "title,author\nÉmile,Rousseau\n".getBytes(StandardCharsets.ISO_8859_1);
        mvc.perform(post("/books/import").contentType("text/csv").content(latin1))
                .andExpect(status().isBadRequest());
        importCsv("title,author\nDune,Herbert\n" + "a".repeat(256) + ",x\n")
                .andExpect(status().isBadRequest());
        assertThat(books.count()).isZero();
    }

    private ResultActions importCsv(String csv) throws Exception {
        return mvc.perform(post("/books/import")
                .contentType("text/csv")
                .content(csv.getBytes(StandardCharsets.UTF_8)));
    }

    private long createBook() throws Exception {
        String json = postJson("/books", "{\"title\": \"Dune\", \"author\": \"Herbert\"}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(json, "$.id").longValue();
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Ann");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}");
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
