package configurator;

/**
 * With {@code ifCount} or more of {@code ifTarget}, you need at least {@code needsCount} of
 * {@code needsTarget}. {@code add} is the part to add if some are missing, or null.
 */
public record RequiresRule(String ifTarget, int ifCount, String needsTarget, int needsCount, String add)
        implements Rule {
}
