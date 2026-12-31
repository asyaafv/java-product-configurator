package configurator;

import java.io.InputStream;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Reads the catalog and configuration files. Strict: a misspelled, missing or repeated field is an error. */
public final class JsonFiles {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .build();

    private JsonFiles() {
    }

    /** The catalog that ships with the program, built from the written spec. */
    public static Catalog marigold() {
        return MAPPER.readValue(JsonFiles.class.getResourceAsStream("/catalog/marigold.json"), Catalog.class);
    }

    public static Catalog readCatalog(InputStream json) {
        return MAPPER.readValue(json, Catalog.class);
    }

    public static Configuration readConfiguration(InputStream json) {
        return MAPPER.readValue(json, Configuration.class);
    }
}
