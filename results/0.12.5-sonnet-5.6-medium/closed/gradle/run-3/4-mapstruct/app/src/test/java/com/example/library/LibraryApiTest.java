package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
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
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class LibraryApiTest {

    @Autowired
    MockMvc mvc;

    private ResultActions postJson(String url, String body, Object... vars) throws Exception {
        return mvc.perform(post(url, vars).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static long idOf(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long createBook() throws Exception {
        return idOf(postJson("/books", """
                {"title": "Dune", "author": "Frank Herbert"}""").andExpect(status().isCreated()));
    }

    private ResultActions borrow(long bookId) throws Exception {
        return borrow(bookId, "Ada");
    }

    private ResultActions borrow(long bookId, String borrower) throws Exception {
        return postJson("/books/{id}/loans", "{\"borrower\": \"" + borrower + "\"}", bookId);
    }

    @Test
    void libraryIsEmptyAtStartup() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void createsListsAndGetsBooks() throws Exception {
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

    @Test
    void acceptsLongTitles() throws Exception {
        String title = "x".repeat(5000);
        postJson("/books", "{\"title\": \"" + title + "\", \"author\": \"A\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"title\": \"T\"}",
            "{\"author\": \"A\"}",
            "{\"title\": \" \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}",
            "null",
            ""
    })
    void rejectsMissingOrBlankBookValues(String body) throws Exception {
        postJson("/books", body).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books")).andExpect(jsonPath("$").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": null}", "{\"borrower\": \"  \"}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        long id = createBook();
        postJson("/books/{id}/loans", body, id).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/books/{id}", id)).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/books/{id}", 999)).andExpect(status().isNotFound());
        borrow(999).andExpect(status().isNotFound());
        mvc.perform(post("/loans/{id}/return", 999)).andExpect(status().isNotFound());
    }

    @Test
    void borrowsAndReturnsBook() throws Exception {
        long bookId = createBook();

        ResultActions loan = borrow(bookId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.borrower").value("Ada"))
                .andExpect(jsonPath("$.returned").value(false));
        long loanId = idOf(loan);

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(false));
        borrow(bookId).andExpect(status().isConflict());

        mvc.perform(post("/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.returned").value(true));

        mvc.perform(get("/books/{id}", bookId)).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/loans/{id}/return", loanId)).andExpect(status().isConflict());
        borrow(bookId).andExpect(status().isCreated());
    }

    @Test
    void concurrentBorrowsLendTheBookOnlyOnce() throws Exception {
        long bookId = createBook();
        Callable<Integer> request = () -> borrow(bookId).andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(8)) {
            List<Integer> statuses = executor
                    .invokeAll(IntStream.range(0, 8).mapToObj(i -> request).toList())
                    .stream()
                    .map(future -> future.resultNow())
                    .toList();

            assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 409);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"title\": ", "{\"title\": {}, \"author\": \"A\"}"})
    void rejectsUnreadableJson(String body) throws Exception {
        postJson("/books", body).andExpect(status().isBadRequest());
    }

    @Test
    void limitsBorrowerToThreeBooksIgnoringCase() throws Exception {
        long firstLoan = idOf(borrow(createBook(), "Ada").andExpect(status().isCreated()));
        borrow(createBook(), "ADA").andExpect(status().isCreated());
        borrow(createBook(), "ada").andExpect(status().isCreated());
        long fourth = createBook();

        borrow(fourth, "aDa").andExpect(status().isConflict());
        mvc.perform(get("/books/{id}", fourth)).andExpect(jsonPath("$.available").value(true));
        borrow(createBook(), "Grace").andExpect(status().isCreated());

        mvc.perform(post("/loans/{id}/return", firstLoan)).andExpect(status().isOk());
        borrow(fourth, "Ada").andExpect(status().isCreated());
        borrow(createBook(), "Ada").andExpect(status().isConflict());
    }

    @Test
    void concurrentBorrowsCannotExceedTheLimit() throws Exception {
        List<Callable<Integer>> requests = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            long bookId = createBook();
            requests.add(() -> borrow(bookId).andReturn().getResponse().getStatus());
        }

        try (var executor = Executors.newFixedThreadPool(10)) {
            List<Integer> statuses = executor.invokeAll(requests).stream()
                    .map(future -> future.resultNow())
                    .toList();

            assertThat(statuses).filteredOn(status -> status == 201).hasSize(3);
            assertThat(statuses).filteredOn(status -> status == 409).hasSize(7);
        }
    }
}
