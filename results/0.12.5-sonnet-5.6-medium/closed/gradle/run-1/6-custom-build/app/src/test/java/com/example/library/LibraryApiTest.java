package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** End-to-end tests over real HTTP. Each test starts with an empty library. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = ClassMode.AFTER_EACH_TEST_METHOD)
class LibraryApiTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @LocalServerPort
    private int port;

    @Test
    void libraryIsEmptyAtStartup() throws Exception {
        assertResponse(get("/books"), 200, "[]");
    }

    @Test
    void createsListsAndFetchesBooks() throws Exception {
        String book = """
                {"id": 1, "title": "Dune", "author": "Frank Herbert", "available": true}""";

        assertResponse(post("/books", """
                {"title": "Dune", "author": "Frank Herbert"}"""), 201, book);
        assertResponse(get("/books"), 200, "[" + book + "]");
        assertResponse(get("/books/1"), 200, book);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"author\": \"A\"}",
            "{\"title\": \"T\"}",
            "{\"title\": \"  \", \"author\": \"A\"}",
            "{\"title\": \"T\", \"author\": \"\"}",
            "{\"title\": null, \"author\": \"A\"}"
    })
    void rejectsInvalidBooks(String body) throws Exception {
        assertThat(post("/books", body).statusCode()).isEqualTo(422);
        assertResponse(get("/books"), 200, "[]");
    }

    @Test
    void rejectsOverlongTitle() throws Exception {
        String body = "{\"title\": \"" + "x".repeat(256) + "\", \"author\": \"A\"}";

        assertThat(post("/books", body).statusCode()).isEqualTo(400);
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        assertThat(get("/books/99").statusCode()).isEqualTo(404);
        assertThat(post("/books/99/loans", "{\"borrower\": \"Ann\"}").statusCode()).isEqualTo(404);
    }

    @Test
    void borrowsAndReturnsABook() throws Exception {
        createBook();

        assertResponse(post("/books/1/loans", "{\"borrower\": \"Ann\"}"), 201,
                "{\"id\": 1, \"bookId\": 1, \"borrower\": \"Ann\", \"returned\": false}");
        assertThat(isAvailable()).isFalse();
        assertThat(post("/books/1/loans", "{\"borrower\": \"Bob\"}").statusCode()).isEqualTo(409);

        assertResponse(post("/loans/1/return", ""), 200,
                "{\"id\": 1, \"bookId\": 1, \"borrower\": \"Ann\", \"returned\": true}");
        assertThat(isAvailable()).isTrue();
        assertThat(post("/loans/1/return", "").statusCode()).isEqualTo(409);

        assertThat(post("/books/1/loans", "{\"borrower\": \"Bob\"}").statusCode()).isEqualTo(201);
        // Returning the old loan again must not free the book that Bob now holds.
        assertThat(post("/loans/1/return", "").statusCode()).isEqualTo(409);
        assertThat(isAvailable()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"   \"}", "{\"borrower\": null}"})
    void rejectsInvalidBorrower(String body) throws Exception {
        createBook();

        assertThat(post("/books/1/loans", body).statusCode()).isEqualTo(422);
        assertThat(isAvailable()).isTrue();
    }

    @Test
    void unknownLoanIsNotFound() throws Exception {
        assertThat(post("/loans/99/return", "").statusCode()).isEqualTo(404);
    }

    @Test
    void concurrentRequestsBorrowAndReturnOnlyOnce() throws Exception {
        createBook();

        assertThat(postConcurrently("/books/1/loans", "{\"borrower\": \"Ann\"}"))
                .containsOnlyOnce(201)
                .containsOnly(201, 409);
        assertThat(postConcurrently("/loans/1/return", ""))
                .containsOnlyOnce(200)
                .containsOnly(200, 409);
    }

    @Test
    void exportsAnEmptyLibraryAsHeaderOnly() throws Exception {
        HttpResponse<String> response = get("/books/export");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow())
                .isEqualToIgnoringWhitespace("text/csv;charset=UTF-8");
        assertThat(response.body()).isEqualTo("id,title,author,available\r\n");
    }

    @Test
    void exportsBooksWithQuotingAndUtf8() throws Exception {
        assertThat(post("/books", """
                {"title": "Emma, \\"annotated\\"", "author": "Zoë\\nBrontë"}""").statusCode()).isEqualTo(201);
        createBook();
        assertThat(post("/books/2/loans", "{\"borrower\": \"Ann\"}").statusCode()).isEqualTo(201);

        assertThat(get("/books/export").body()).isEqualTo("id,title,author,available\r\n"
                + "1,\"Emma, \"\"annotated\"\"\",\"Zoë\nBrontë\",true\r\n"
                + "2,Dune,Frank Herbert,false\r\n");
    }

    @Test
    void importsBooks() throws Exception {
        String csv = "title,author\r\n"
                + "Dune,Frank Herbert\r\n"
                + "\"Emma, \"\"annotated\"\"\",\"Zoë\nBrontë\"\r\n";

        assertResponse(importCsv(csv), 201, "{\"imported\": 2}");
        assertResponse(get("/books"), 200, """
                [{"id": 1, "title": "Dune", "author": "Frank Herbert", "available": true},
                 {"id": 2, "title": "Emma, \\"annotated\\"", "author": "Zoë\\nBrontë", "available": true}]""");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert",
            "title,author\nDune,Frank Herbert\n",
            "\uFEFFtitle,author\r\nDune,Frank Herbert\r\n"
    })
    void importAcceptsCommonFileVariations(String csv) throws Exception {
        assertResponse(importCsv(csv), 201, "{\"imported\": 1}");
    }

    @Test
    void importsNothingFromHeaderOnly() throws Exception {
        assertResponse(importCsv("title,author\n"), 201, "{\"imported\": 0}");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "Dune,Frank Herbert\n",
            "author,title\nFrank Herbert,Dune\n",
            "title,author\nDune,Frank Herbert\nEmma,Jane Austen,extra\n",
            "title,author\nDune,Frank Herbert\n\"Emma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\n\"Emma\"x,Jane Austen\n"
    })
    void rejectsInvalidCsvWithoutImportingAnything(String csv) throws Exception {
        assertThat(importCsv(csv).statusCode()).isEqualTo(400);
        assertResponse(get("/books"), 200, "[]");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "title,author\nDune,Frank Herbert\n,Nobody\n",
            "title,author\nDune,Frank Herbert\nEmma,\n",
            "title,author\nDune,Frank Herbert\nEmma,\"  \"\n",
            "title,author\nDune,Frank Herbert\n\nEmma,Jane Austen\n",
            "title,author\nDune,Frank Herbert\nEmma\n"
    })
    void rejectsMissingOrBlankCsvValuesWithoutImportingAnything(String csv) throws Exception {
        assertThat(importCsv(csv).statusCode()).isEqualTo(422);
        assertResponse(get("/books"), 200, "[]");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void unreadableBorrowRequestIsBadRequest(String body) throws Exception {
        createBook();

        assertThat(post("/books/1/loans", body).statusCode()).isEqualTo(400);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", ""})
    void unreadableBookIsBadRequest(String body) throws Exception {
        assertThat(post("/books", body).statusCode()).isEqualTo(400);
    }

    @Test
    void borrowerCanHaveAtMostThreeBooksIgnoringCase() throws Exception {
        for (int i = 0; i < 5; i++) {
            createBook();
        }
        assertThat(borrow(1, "Ann")).isEqualTo(201);
        assertThat(borrow(2, "ANN")).isEqualTo(201);
        assertThat(borrow(3, "ann")).isEqualTo(201);

        assertThat(borrow(4, "aNN")).isEqualTo(409);
        assertResponse(get("/books/4"), 200,
                "{\"id\": 4, \"title\": \"Dune\", \"author\": \"Frank Herbert\", \"available\": true}");
        assertThat(borrow(4, "Bob")).isEqualTo(201);

        assertThat(post("/loans/2/return", "").statusCode()).isEqualTo(200);
        assertThat(borrow(2, "Ann")).isEqualTo(201);
        assertThat(borrow(5, "Ann")).isEqualTo(409);
    }

    /** Many rounds, because a race does not show up every time. */
    @Test
    void onlyOneOfSimultaneousBorrowersGetsTheBook() throws Exception {
        int rounds = 30;
        int borrowers = 50;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int bookId = 1; bookId <= rounds; bookId++) {
                createBook();
                String path = "/books/" + bookId + "/loans";
                // Holds every request back until all of them are ready to be sent.
                CyclicBarrier start = new CyclicBarrier(borrowers);
                List<Callable<Integer>> requests = new ArrayList<>();
                for (int i = 0; i < borrowers; i++) {
                    // Different names for each request and round, so the loan limit cannot hide a double loan.
                    String body = "{\"borrower\": \"reader-" + bookId + "-" + i + "\"}";
                    requests.add(() -> {
                        start.await(10, TimeUnit.SECONDS);
                        return post(path, body).statusCode();
                    });
                }

                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : executor.invokeAll(requests)) {
                    statuses.add(result.get());
                }

                assertThat(statuses).as("round %d", bookId)
                        .containsOnly(201, 409)
                        .containsOnlyOnce(201);
            }
        }
    }

    @Test
    void concurrentLoansDoNotExceedTheLimit() throws Exception {
        for (int i = 0; i < 20; i++) {
            createBook();
        }
        List<CompletableFuture<HttpResponse<String>>> futures = new ArrayList<>();
        for (int id = 1; id <= 20; id++) {
            futures.add(http.sendAsync(postRequest("/books/" + id + "/loans", "{\"borrower\": \"Ann\"}"),
                    BodyHandlers.ofString()));
        }

        assertThat(futures.stream().map(future -> future.join().statusCode()).toList())
                .containsOnly(201, 409)
                .filteredOn(status -> status == 201)
                .hasSize(3);
    }

    private int borrow(int bookId, String borrower) throws Exception {
        return post("/books/" + bookId + "/loans", "{\"borrower\": \"" + borrower + "\"}").statusCode();
    }

    @Test
    void rejectsOverlongValueInCsv() throws Exception {
        assertThat(importCsv("title,author\nDune,A\n" + "x".repeat(256) + ",B\n").statusCode()).isEqualTo(400);
        assertResponse(get("/books"), 200, "[]");
    }

    @Test
    void rejectsCsvThatIsNotUtf8() throws Exception {
        byte[] latin1 = "title,author\nEmma,Brontë\n".getBytes(StandardCharsets.ISO_8859_1);

        assertThat(importCsv(BodyPublishers.ofByteArray(latin1)).statusCode()).isEqualTo(400);
        assertResponse(get("/books"), 200, "[]");
    }

    private HttpResponse<String> importCsv(String csv) throws IOException, InterruptedException {
        return importCsv(BodyPublishers.ofString(csv));
    }

    private HttpResponse<String> importCsv(HttpRequest.BodyPublisher body) throws IOException, InterruptedException {
        HttpRequest request = request("/books/import").header("Content-Type", "text/csv").POST(body).build();
        return http.send(request, BodyHandlers.ofString());
    }

    private void createBook() throws Exception {
        assertThat(post("/books", "{\"title\": \"Dune\", \"author\": \"Frank Herbert\"}").statusCode())
                .isEqualTo(201);
    }

    private boolean isAvailable() throws Exception {
        return json.readTree(get("/books/1").body()).get("available").asBoolean();
    }

    private void assertResponse(HttpResponse<String> response, int status, String expectedBody) {
        assertThat(response.statusCode()).isEqualTo(status);
        JsonNode actual = json.readTree(response.body());
        assertThat(actual).isEqualTo(json.readTree(expectedBody));
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return http.send(request(path).GET().build(), BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws IOException, InterruptedException {
        return http.send(postRequest(path, body), BodyHandlers.ofString());
    }

    private List<Integer> postConcurrently(String path, String body) {
        List<CompletableFuture<HttpResponse<String>>> futures = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            futures.add(http.sendAsync(postRequest(path, body), BodyHandlers.ofString()));
        }
        return futures.stream().map(future -> future.join().statusCode()).toList();
    }

    private HttpRequest postRequest(String path, String body) {
        return request(path)
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(body))
                .build();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }
}
