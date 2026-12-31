package configurator;

/** Something a customer can pick. */
public record Part(String id, String category, String one, String many, long priceCents) {
}
