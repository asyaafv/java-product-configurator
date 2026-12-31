package configurator;

/** {@code first} and {@code second} can't be in the same configuration. */
public record ExcludesRule(String first, String second) implements Rule {
}
