package configurator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandLineTest {

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    private int check(Path file) {
        return CommandLine.check(JsonFiles.marigold(), file, new PrintStream(output, true, StandardCharsets.UTF_8));
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void printsTheVerdictAdditionsAndTotal() {
        assertEquals(0, check(Path.of("examples/valid.json")));
        assertTrue(printed().contains("R200: VALID"));
        assertTrue(printed().contains("1 x storage controller: With 1 or more 8 TB drives"));
        assertTrue(printed().contains("Total: $10,955.00"));
    }

    @Test
    void printsProblemsAndNoTotal() {
        assertEquals(1, check(Path.of("examples/too-many-processors.json")));
        assertTrue(printed().contains("The R200 holds at most 2 processors, but you picked 3."));
        assertTrue(printed().contains("can't combine 32 GB memory modules with 64 GB memory modules"));
        assertTrue(!printed().contains("Total"));
    }

    @Test
    void explainsAFileItCannotUse(@TempDir Path folder) throws IOException {
        Path badQuantity = Files.writeString(folder.resolve("bad.json"),
                "{\"product\": \"R200\", \"parts\": {\"CPU-16\": 0}}");
        assertEquals(2, check(badQuantity));
        assertTrue(printed().contains("The quantity of CPU-16 must be between 1 and 1000."), printed());

        Path partListedTwice = Files.writeString(folder.resolve("twice.json"),
                "{\"product\": \"R200\", \"parts\": {\"CPU-16\": 3, \"MEM-32\": 1, \"CPU-16\": 1}}");
        assertEquals(2, check(partListedTwice));

        assertEquals(2, check(folder.resolve("missing.json")));
        assertEquals(2, check(Files.writeString(folder.resolve("broken.json"), "{ not json")));
    }
}
