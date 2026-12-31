package configurator;

import java.nio.file.Path;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import tools.jackson.core.StreamReadFeature;

/** Starts the web service, or checks one file with {@code check FILE}. */
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        if (args.length == 2 && args[0].equals("check")) {
            System.exit(CommandLine.check(JsonFiles.marigold(), Path.of(args[1]), System.out));
        }
        SpringApplication.run(Application.class, args);
    }

    /** Refuses a request that lists the same part twice. Otherwise only the last quantity would count. */
    @Bean
    JsonMapperBuilderCustomizer refuseRepeatedFields() {
        return builder -> builder.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION);
    }
}
