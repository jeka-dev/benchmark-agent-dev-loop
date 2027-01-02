package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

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
            "{\"title\": null, \"author\": \"A\"}",
            "not json",
            ""
    })
    void rejectsInvalidBooks(String body) throws Exception {
        assertThat(post("/books", body).statusCode()).isEqualTo(400);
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
    @ValueSource(strings = {"{}", "{\"borrower\": \"\"}", "{\"borrower\": \"   \"}", "{\"borrower\": null}", ""})
    void rejectsInvalidBorrower(String body) throws Exception {
        createBook();

        assertThat(post("/books/1/loans", body).statusCode()).isEqualTo(400);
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
