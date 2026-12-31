package configurator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The real Marigold rules, end to end. */
class ConfiguratorTest {

    private final Catalog marigold = JsonFiles.marigold();

    private ConfigurationResult configure(Map<String, Integer> parts) {
        return new Configurator().configure(marigold, new Configuration("R200", parts));
    }

    private static Map<String, Integer> quantities(ConfigurationResult result) {
        Map<String, Integer> quantities = new HashMap<>();
        result.partsList().forEach(line -> quantities.put(line.part(), line.quantity()));
        return quantities;
    }

    @Test
    void completesPricesAndListsAValidConfiguration() {
        ConfigurationResult result = configure(Map.of("CPU-16", 2, "MEM-64", 8, "SSD-8", 4, "NET-10", 1));

        assertTrue(result.valid());
        assertEquals(
                List.of(
                        new PartsListLine(1, "R200", "Marigold R200 chassis", 1, 0, 145_000),
                        new PartsListLine(2, "CPU-16", "16-core processor", 2, 0, 118_000),
                        new PartsListLine(3, "MEM-64", "64 GB memory module", 8, 0, 31_000),
                        new PartsListLine(4, "SSD-8", "8 TB drive", 4, 0, 89_000),
                        new PartsListLine(5, "NET-10", "10 Gb network adapter", 1, 0, 21_000),
                        new PartsListLine(6, "CTRL-1", "storage controller", 1, 1, 42_000),
                        new PartsListLine(7, "PSU-800", "800 W power supply", 2, 2, 19_000),
                        new PartsListLine(8, "FAN-HA", "high-airflow fan kit", 1, 1, 9_500)),
                result.partsList());
        // 145,000 + 236,000 + 248,000 + 356,000 + 21,000 + 42,000 + 38,000 + 9,500
        assertEquals(1_095_500, result.totalCents());
    }

    @Test
    void bigProcessorsGetBigPowerSupplies() {
        assertEquals(Map.of("R200", 1, "CPU-32", 2, "MEM-32", 2, "PSU-1600", 2),
                quantities(configure(Map.of("CPU-32", 2, "MEM-32", 2))));
    }

    @Test
    void namesThatStartWithANumberStayReadable() {
        assertEquals("With 1 or more 32-core processors, the R200 needs at least 1 x 1600 W power supply.",
                configure(Map.of("CPU-32", 1, "MEM-32", 2)).additions().getFirst().reason());
    }

    @Test
    void secondPowerSupplyMatchesTheOnePicked() {
        assertEquals(Map.of("R200", 1, "CPU-16", 2, "MEM-32", 2, "PSU-1600", 2),
                quantities(configure(Map.of("CPU-16", 2, "MEM-32", 2, "PSU-1600", 1))));
    }

    @Test
    void anInvalidConfigurationHasNoPriceOrPartsList() {
        ConfigurationResult result = configure(Map.of("CPU-16", 1, "MEM-32", 4, "SSD-8", 2, "NET-10", 4));

        assertFalse(result.valid());
        assertEquals(List.of("The R200 holds at most 4 adapters, but you picked 4 and 1 was added."),
                result.problems());
        assertEquals(List.of(), result.partsList());
        assertNull(result.totalCents());
    }

    @Test
    void saysWhenOneOfTwoClashingPartsWasAdded() {
        assertEquals(
                List.of("The R200 can't combine 800 W power supplies with 1600 W power supplies, "
                        + "but 1600 W power supplies had to be added."),
                configure(Map.of("CPU-32", 1, "MEM-32", 1, "PSU-800", 1)).problems());
    }

    @Test
    void anEmptyConfigurationSaysWhatTheCustomerMustChoose() {
        assertEquals(
                List.of(
                        "The R200 needs at least 1 processor, but you picked 0.",
                        "The R200 needs at least 1 memory module, but you picked 0."),
                configure(Map.of()).problems());
    }

    @Test
    void pickingTheCompletedPartsAgainAddsNothing() {
        ConfigurationResult first = configure(Map.of("CPU-32", 2, "MEM-64", 8, "SSD-8", 4, "NET-100", 2));
        Map<String, Integer> completed = quantities(first);
        completed.remove("R200");

        ConfigurationResult second = configure(completed);

        assertEquals(List.of(), second.additions());
        assertEquals(first.totalCents(), second.totalCents());
    }

    @Test
    void refusesUnknownItemsAndImpossibleQuantities() {
        assertEquals("Unknown parts: CPU-99, XYZ.",
                assertThrows(InvalidConfigurationException.class,
                        () -> configure(Map.of("XYZ", 1, "CPU-99", 1, "CPU-16", 1))).getMessage());
        assertThrows(InvalidConfigurationException.class, () -> configure(Map.of("CPU-16", 0)));
        assertThrows(InvalidConfigurationException.class, () -> configure(Map.of("CPU-16", -1)));
        assertThrows(InvalidConfigurationException.class, () -> configure(Map.of("CPU-16", Integer.MAX_VALUE)));
        assertThrows(InvalidConfigurationException.class,
                () -> new Configurator().configure(marigold, new Configuration("R900", Map.of())));
        assertThrows(InvalidConfigurationException.class, () -> new Configuration("R200\0", Map.of()));
    }
}
