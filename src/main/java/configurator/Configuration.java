package configurator;

import java.util.Map;

/** What the customer picked: a product, and how many of each part, by part ID. */
public record Configuration(String product, Map<String, Integer> parts) {

    /** Far above any real order. It also keeps the sums well inside what an int can hold. */
    private static final int MAX_QUANTITY = 1000;

    public Configuration {
        if (product == null || product.isBlank()) {
            throw new InvalidConfigurationException("A configuration needs a product.");
        }
        if (product.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidConfigurationException("The product contains characters that aren't allowed.");
        }
        if (parts == null) {
            throw new InvalidConfigurationException("A configuration needs a list of parts, even an empty one.");
        }
        parts.forEach((part, quantity) -> {
            if (quantity == null || quantity < 1 || quantity > MAX_QUANTITY) {
                throw new InvalidConfigurationException(
                        "The quantity of " + part + " must be between 1 and " + MAX_QUANTITY + ".");
            }
        });
        parts = Map.copyOf(parts);
    }

    /** How many of this exact part were picked. A part that wasn't picked counts as 0. */
    public int count(String part) {
        return parts.getOrDefault(part, 0);
    }
}
