package configurator;

/** At least {@code min} of {@code target}. {@code add} is the part to add if some are missing, or null. */
public record MinimumRule(String target, int min, String add) implements Rule {
}
