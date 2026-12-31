package configurator;

import java.util.ArrayList;
import java.util.List;

/** Turns what a customer picked into an answer: valid or not, why, the price, and the parts list. */
public class Configurator {

    private final RuleEngine engine = new RuleEngine();

    public ConfigurationResult configure(Catalog catalog, Configuration picked) {
        rejectUnknownItems(catalog, picked);

        RuleEngine.Completion completion = engine.complete(catalog, picked);
        String product = catalog.product().id();
        if (!completion.problems().isEmpty()) {
            return new ConfigurationResult(
                    product, false, completion.problems(), completion.additions(), List.of(), null);
        }

        List<PartsListLine> partsList = partsList(catalog, picked, completion.configuration());
        long total = partsList.stream().mapToLong(PartsListLine::totalCents).sum();
        return new ConfigurationResult(product, true, List.of(), completion.additions(), partsList, total);
    }

    private void rejectUnknownItems(Catalog catalog, Configuration picked) {
        if (!picked.product().equals(catalog.product().id())) {
            throw new InvalidConfigurationException("Unknown product: " + picked.product() + ".");
        }
        List<String> unknown = picked.parts().keySet().stream()
                .filter(id -> catalog.part(id).isEmpty())
                .sorted()
                .toList();
        if (!unknown.isEmpty()) {
            throw new InvalidConfigurationException("Unknown parts: " + String.join(", ", unknown) + ".");
        }
    }

    /** The chassis first, then the parts in catalog order, so the same order always gives the same list. */
    private List<PartsListLine> partsList(Catalog catalog, Configuration picked, Configuration complete) {
        List<PartsListLine> lines = new ArrayList<>();
        Product product = catalog.product();
        lines.add(new PartsListLine(1, product.id(), product.name() + " chassis", 1, 0, product.basePriceCents()));
        for (Part part : catalog.parts()) {
            int quantity = complete.count(part.id());
            if (quantity > 0) {
                lines.add(new PartsListLine(lines.size() + 1, part.id(), part.one(), quantity,
                        quantity - picked.count(part.id()), part.priceCents()));
            }
        }
        return List.copyOf(lines);
    }
}
