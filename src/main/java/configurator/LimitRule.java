package configurator;

/** At most {@code max} of {@code target}. A target is a part ID or a category ID. */
public record LimitRule(String target, int max) implements Rule {
}
