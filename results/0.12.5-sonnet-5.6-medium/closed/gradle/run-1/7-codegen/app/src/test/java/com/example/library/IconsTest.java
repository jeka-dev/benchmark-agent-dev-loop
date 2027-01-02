package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IconsTest {

    /** SHA-256 of book.svg in the Bootstrap Icons 1.11.3 release. */
    private static final String BOOK_SVG_SHA256 = "ae330ec1609b0a49ba94635e80eeffaf380e1a619affcc3881066407fadcdafb";

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Test
    void servesAnIconUnchanged() throws Exception {
        HttpResponse<byte[]> response = get("/icons/book.svg");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValue("image/svg+xml");
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(response.body());
        assertThat(HexFormat.of().formatHex(digest)).isEqualTo(BOOK_SVG_SHA256);
    }

    @Test
    void indexListsTheBookIconsInOrderAndAllAreServed() throws Exception {
        HttpResponse<byte[]> response = get("/icons/index.json");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValue("application/json");

        String[] names = JsonMapper.builder().build().readValue(response.body(), String[].class);

        assertThat(names).contains("book.svg", "bookshelf.svg")
                .allMatch(name -> name.startsWith("book") && name.endsWith(".svg"))
                .doesNotHaveDuplicates()
                .containsExactlyElementsOf(Arrays.stream(names).sorted().toList());
        for (String name : names) {
            assertThat(get("/icons/" + name).statusCode()).as(name).isEqualTo(200);
        }
    }

    @Test
    void otherIconsAreNotIncluded() throws Exception {
        assertThat(get("/icons/alarm.svg").statusCode()).isEqualTo(404);
    }

    private HttpResponse<byte[]> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
        return http.send(request, BodyHandlers.ofByteArray());
    }
}
