package configurator;

import java.util.List;

/** A tiny catalog, so each engine test can bring only the rules it is about. */
final class TestCatalog {

    private TestCatalog() {
    }

    static Catalog with(Rule... rules) {
        return new Catalog(
                new Product("T1", "Test server", 1000),
                List.of(
                        new Category("processors", "processor", "processors"),
                        new Category("power", "power supply", "power supplies"),
                        new Category("adapters", "adapter", "adapters"),
                        new Category("cooling", "cooling option", "cooling options")),
                List.of(
                        new Part("CPU-A", "processors", "small processor", "small processors", 100),
                        new Part("CPU-B", "processors", "big processor", "big processors", 200),
                        new Part("PSU-A", "power", "small supply", "small supplies", 10),
                        new Part("PSU-B", "power", "big supply", "big supplies", 20),
                        new Part("CTRL", "adapters", "controller", "controllers", 50),
                        new Part("FAN", "cooling", "fan", "fans", 5)),
                List.of(rules));
    }
}
