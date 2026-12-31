package configurator.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import configurator.Catalog;
import configurator.JsonFiles;
import configurator.Product;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Real HTTP requests to the running service, with a real PostgreSQL behind it. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiIT {

    private static final String VALID = """
            {"product": "R200", "parts": {"CPU-16": 2, "MEM-64": 8, "SSD-8": 4, "NET-10": 1}}""";
    private static final String TOO_MANY_PROCESSORS = """
            {"product": "R200", "parts": {"CPU-16": 3, "MEM-32": 4}}""";

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JsonMapper json;

    @Autowired
    private CatalogRepository catalogs;

    @Autowired
    private JdbcClient jdbc;

    private HttpResponse<String> send(String method, String path, String body)
            throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body))
                .build(), BodyHandlers.ofString());
    }

    private JsonNode body(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    private long savedCount() {
        return jdbc.sql("select count(*) from saved_configuration").query(Long.class).single();
    }

    @Test
    void theDatabaseGivesBackTheSameCatalogAsTheFile() {
        assertEquals(JsonFiles.marigold(), catalogs.find("R200").orElseThrow());
    }

    @Test
    void aProductThatLeftTheCatalogFileIsGone() {
        jdbc.sql("insert into product (id, name, base_price_cents) values ('OLD', 'Old server', 1)").update();

        catalogs.replace(JsonFiles.marigold());

        assertTrue(catalogs.find("OLD").isEmpty());
    }

    @Test
    void catalogLoadsAtTheSameTimeDoNotClash() throws Exception {
        try (var threads = Executors.newFixedThreadPool(8)) {
            List<Callable<Void>> starts = Collections.nCopies(16, () -> {
                catalogs.replace(JsonFiles.marigold());
                return null;
            });
            for (var start : threads.invokeAll(starts)) {
                start.get();
            }
        }
        assertEquals(JsonFiles.marigold(), catalogs.find("R200").orElseThrow());
    }

    @Test
    void checksAValidConfiguration() throws Exception {
        HttpResponse<String> response = send("POST", "/api/configurations/check", VALID);

        assertEquals(200, response.statusCode());
        assertTrue(body(response).get("valid").asBoolean());
        assertEquals(1_095_500, body(response).get("totalCents").asLong());
        assertEquals(236_000, body(response).get("partsList").get(1).get("totalCents").asLong());
    }

    @Test
    void explainsAnInvalidConfiguration() throws Exception {
        HttpResponse<String> response = send("POST", "/api/configurations/check", TOO_MANY_PROCESSORS);

        assertEquals(200, response.statusCode());
        assertEquals("The R200 holds at most 2 processors, but you picked 3.",
                body(response).get("problems").get(0).asString());
        assertTrue(body(response).get("totalCents").isNull());
    }

    @Test
    void savesAndReadsBack() throws Exception {
        HttpResponse<String> created = send("POST", "/api/configurations", VALID);
        assertEquals(201, created.statusCode());

        HttpResponse<String> read = send("GET", created.headers().firstValue("Location").orElseThrow(), null);
        assertEquals(200, read.statusCode());
        assertEquals(body(created), body(read));
        assertEquals(1_095_500, body(read).get("totalCents").asLong());
        assertEquals(8, body(read).get("partsList").size());
    }

    @Test
    void aSavedPriceDoesNotChangeWithTheCatalog() throws Exception {
        String location = send("POST", "/api/configurations", VALID).headers().firstValue("Location").orElseThrow();
        Catalog original = JsonFiles.marigold();
        Product dearer = new Product("R200", "Marigold R200", 999_999);
        try {
            catalogs.replace(new Catalog(dearer, original.categories(), original.parts(), original.rules()));

            assertEquals(1_950_499, body(send("POST", "/api/configurations/check", VALID)).get("totalCents").asLong());
            assertEquals(1_095_500, body(send("GET", location, null)).get("totalCents").asLong());
        } finally {
            catalogs.replace(original);
        }
    }

    @Test
    void doesNotSaveAnInvalidConfiguration() throws Exception {
        long before = savedCount();

        HttpResponse<String> response = send("POST", "/api/configurations", TOO_MANY_PROCESSORS);

        assertEquals(422, response.statusCode());
        assertEquals(1, body(response).get("problems").size());
        assertEquals(before, savedCount());
    }

    @Test
    void answersBadRequestsWithAReason() throws Exception {
        assertBadRequest("{\"product\": \"R200\", \"parts\": {\"CPU-99\": 1}}", "Unknown parts: CPU-99.");
        assertBadRequest("{\"product\": \"R900\", \"parts\": {}}", "Unknown product: R900.");
        assertBadRequest("{\"product\": \"R200\", \"parts\": {\"CPU-16\": 0}}", "must be between 1 and 1000");
        assertBadRequest("{\"product\": \"R200\"}", "needs a list of parts");
        assertBadRequest("{\"product\": \"R200\", \"parts\": {\"CPU-16\": 1.5}}", "");
        assertBadRequest("{\"product\": \"R200\", \"parts\": {}, \"extra\": 1}", "");
        assertBadRequest("{\"product\": \"R200\", \"parts\": {\"CPU-16\": 3, \"CPU-16\": 1}}", "");
        assertBadRequest("{\"product\": \"R200\\u0000\", \"parts\": {}}", "");
        assertBadRequest("{ not json", "");
    }

    private void assertBadRequest(String request, String reason) throws Exception {
        HttpResponse<String> response = send("POST", "/api/configurations/check", request);
        assertEquals(400, response.statusCode(), request);
        assertTrue(body(response).get("detail").asString().contains(reason), response.body());
    }

    @Test
    void answersNotFound() throws Exception {
        assertEquals(404, send("GET", "/api/products/R900", null).statusCode());
        assertEquals(404,
                send("GET", "/api/configurations/00000000-0000-0000-0000-000000000000", null).statusCode());
        assertEquals(400, send("GET", "/api/configurations/not-an-id", null).statusCode());
    }

    @Test
    void listsWhatCanBePicked() throws Exception {
        JsonNode product = body(send("GET", "/api/products/R200", null));
        assertEquals(12, product.get("parts").size());
        assertEquals("minimum", product.get("rules").get(0).get("kind").asString());
    }
}
