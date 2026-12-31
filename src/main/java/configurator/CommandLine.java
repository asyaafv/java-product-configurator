package configurator;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import tools.jackson.core.JacksonException;

/** Checks one configuration file without a server or database: {@code check examples/valid.json}. */
public final class CommandLine {

    private CommandLine() {
    }

    /** Returns the exit code: 0 for valid, 1 for not valid, 2 if the file can't be used. */
    public static int check(Catalog catalog, Path file, PrintStream out) {
        ConfigurationResult result;
        try (InputStream json = Files.newInputStream(file)) {
            result = new Configurator().configure(catalog, JsonFiles.readConfiguration(json));
        } catch (IOException | JacksonException | InvalidConfigurationException e) {
            out.println("Can't use " + file + ": " + reason(e));
            return 2;
        }
        print(result, out);
        return result.valid() ? 0 : 1;
    }

    private static String reason(Exception e) {
        // Jackson wraps an exception thrown by our own record, so look inside for the clear message.
        Throwable cause = e.getCause() instanceof InvalidConfigurationException ? e.getCause() : e;
        return cause instanceof JacksonException json ? json.getOriginalMessage() : cause.getMessage();
    }

    private static void print(ConfigurationResult result, PrintStream out) {
        out.println(result.product() + ": " + (result.valid() ? "VALID" : "NOT VALID"));

        if (!result.problems().isEmpty()) {
            out.println("\nProblems");
            result.problems().forEach(problem -> out.println("  - " + problem));
        }
        if (!result.additions().isEmpty()) {
            out.println("\nAdded for you");
            result.additions().forEach(addition -> out.println(
                    "  - " + addition.quantity() + " x " + addition.name() + ": " + addition.reason()));
        }
        if (result.valid()) {
            out.println("\nParts list");
            for (PartsListLine line : result.partsList()) {
                out.printf(Locale.US, "  %2d  %-9s %-26s %3d x %11s = %12s%n", line.line(), line.part(), line.name(),
                        line.quantity(), dollars(line.unitPriceCents()), dollars(line.totalCents()));
            }
            out.println("\nTotal: " + dollars(result.totalCents()));
        }
    }

    private static String dollars(long cents) {
        return String.format(Locale.US, "$%,d.%02d", cents / 100, cents % 100);
    }
}
