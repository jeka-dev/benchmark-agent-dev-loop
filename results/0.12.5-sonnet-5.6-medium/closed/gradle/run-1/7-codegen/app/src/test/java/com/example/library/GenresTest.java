package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GenresTest {

    @LocalServerPort
    private int port;

    /** Compares with the catalog itself, so that adding a genre does not require changing this test. */
    @Test
    void listsTheGenresOfTheCatalogInOrder() throws Exception {
        JsonMapper json = JsonMapper.builder().build();
        JsonNode expected = json.readTree(Files.readString(Path.of("catalog/genres.json")));
        for (JsonNode genre : expected) {
            ObjectNode object = (ObjectNode) genre;
            object.remove("restricted");
            if (!object.has("minAge")) {
                object.putNull("minAge");
            }
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/genres")).build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json.readTree(response.body())).isEqualTo(expected);
    }
}
