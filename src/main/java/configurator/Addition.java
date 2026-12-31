package configurator;

/** A part the configurator added, and the rule that made it necessary. */
public record Addition(String part, String name, int quantity, String reason) {
}
