package configurator;

import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Times a full check in memory, with no web server or database. The name doesn't end in "Test", so normal
 * test runs skip it. Run it with {@code mvnw test -Dtest=EngineBenchmark}.
 */
class EngineBenchmark {

    private static final int WARMUP = 200_000;
    private static final int SAMPLES = 100_000;

    @Test
    void timeAFullCheck() {
        Catalog catalog = JsonFiles.marigold();
        Configurator configurator = new Configurator();
        Configuration picked = new Configuration("R200", Map.of("CPU-16", 2, "MEM-64", 8, "SSD-8", 4, "NET-10", 1));

        long totals = 0; // Used below, so the compiler can't skip the work.
        for (int i = 0; i < WARMUP; i++) {
            totals += configurator.configure(catalog, picked).totalCents();
        }
        long[] nanos = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            long start = System.nanoTime();
            totals += configurator.configure(catalog, picked).totalCents();
            nanos[i] = System.nanoTime() - start;
        }
        if (totals != 1_095_500L * (WARMUP + SAMPLES)) {
            throw new AssertionError("A check gave the wrong total.");
        }

        Arrays.sort(nanos);
        System.out.printf("BENCHMARK %d checks, %d rules: median %.1f us, p95 %.1f us, p99 %.1f us%n",
                SAMPLES, catalog.rules().size(), nanos[SAMPLES / 2] / 1000.0,
                nanos[SAMPLES * 95 / 100] / 1000.0, nanos[SAMPLES * 99 / 100] / 1000.0);
    }
}
