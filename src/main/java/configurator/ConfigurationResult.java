package configurator;

import java.util.List;

/**
 * The answer to a configuration. When it isn't valid there is no parts list and no total, so nobody can
 * build or quote something that doesn't work.
 */
public record ConfigurationResult(
        String product,
        boolean valid,
        List<String> problems,
        List<Addition> additions,
        List<PartsListLine> partsList,
        Long totalCents) {
}
