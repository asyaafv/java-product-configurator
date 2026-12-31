package configurator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;

class CatalogTest {

    private static String marigoldJson() throws IOException {
        try (var json = CatalogTest.class.getResourceAsStream("/catalog/marigold.json")) {
            return new String(json.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Catalog read(String json) {
        return JsonFiles.readCatalog(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void changingTheDataChangesTheAnswer() throws IOException {
        String original = marigoldJson();
        String changed = original.replaceFirst("(\"target\": \"processors\",\\s+\"max\": )2", "$14");
        assertTrue(!changed.equals(original), "the processor limit wasn't found in the data file");
        Configuration threeProcessors = new Configuration("R200", Map.of("CPU-16", 3, "MEM-32", 4));

        assertEquals(List.of("The R200 holds at most 2 processors, but you picked 3."),
                new Configurator().configure(read(original), threeProcessors).problems());
        assertEquals(List.of(), new Configurator().configure(read(changed), threeProcessors).problems());
    }

    @Test
    void refusesARuleAboutAnUnknownPart() {
        var error = assertThrows(IllegalArgumentException.class, () -> TestCatalog.with(new LimitRule("CPU-Z", 1)));
        assertTrue(error.getMessage().contains("Unknown target CPU-Z"));
    }

    @Test
    void refusesARuleThatAddsAPartThatWouldNotHelp() {
        assertThrows(IllegalArgumentException.class, () -> TestCatalog.with(new MinimumRule("power", 1, "FAN")));
        assertThrows(IllegalArgumentException.class, () -> TestCatalog.with(new MinimumRule("PSU-A", 1, "PSU-B")));
        assertThrows(IllegalArgumentException.class,
                () -> TestCatalog.with(new RequiresRule("CTRL", 1, "power", 1, "NOPE")));
    }

    @Test
    void refusesMisspelledOrMissingFields() throws IOException {
        String original = marigoldJson();
        assertThrows(JacksonException.class, () -> read(original.replaceFirst("\"max\"", "\"extra\": 1, \"max\"")));
        assertThrows(JacksonException.class, () -> read(original.replaceFirst(",\\s+\"max\": 2", "")));
        assertThrows(JacksonException.class, () -> read(original.replaceFirst("\"limit\"", "\"limits\"")));
    }
}
