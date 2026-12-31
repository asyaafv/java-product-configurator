package configurator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Decides whether a configuration is valid, explains why not, and adds the parts it is missing. */
public class RuleEngine {

    /** What {@link #complete} worked out: the full configuration, what was added, and what is still wrong. */
    public record Completion(Configuration configuration, List<Addition> additions, List<String> problems) {
    }

    /** Returns one sentence per broken rule. An empty list means the configuration is valid. */
    public List<String> check(Catalog catalog, Configuration config) {
        return check(catalog, config, config);
    }

    /**
     * Adds missing parts, then checks the result.
     *
     * <p>Adding a part can set off another rule, so this goes through the rules again until a full pass
     * adds nothing. That always happens. Parts are only ever added, never removed, so once a rule has
     * what it needs, it keeps it. Each rule therefore adds parts at most once.
     */
    public Completion complete(Catalog catalog, Configuration picked) {
        Configuration current = picked;
        List<Addition> additions = new ArrayList<>();

        boolean addedSomething = true;
        while (addedSomething) {
            addedSomething = false;
            for (Rule rule : catalog.rules()) {
                Optional<Addition> addition = missingPart(catalog, current, rule);
                if (addition.isPresent()) {
                    additions.add(addition.get());
                    current = withAdded(current, addition.get());
                    addedSomething = true;
                }
            }
        }

        return new Completion(current, List.copyOf(additions), check(catalog, picked, current));
    }

    private List<String> check(Catalog catalog, Configuration picked, Configuration current) {
        List<String> problems = new ArrayList<>();
        for (Rule rule : catalog.rules()) {
            if (isBroken(catalog, current, rule)) {
                problems.add(describe(catalog, rule) + whatWasPicked(catalog, picked, current, rule) + ".");
            }
        }
        return List.copyOf(problems);
    }

    private boolean isBroken(Catalog catalog, Configuration config, Rule rule) {
        return switch (rule) {
            case LimitRule limit -> catalog.count(config, limit.target()) > limit.max();
            case MinimumRule minimum -> catalog.count(config, minimum.target()) < minimum.min();
            case RequiresRule requires -> catalog.count(config, requires.ifTarget()) >= requires.ifCount()
                    && catalog.count(config, requires.needsTarget()) < requires.needsCount();
            case ExcludesRule excludes -> catalog.count(config, excludes.first()) > 0
                    && catalog.count(config, excludes.second()) > 0;
        };
    }

    /** The rule as a sentence, without its full stop. */
    private String describe(Catalog catalog, Rule rule) {
        String product = "The " + catalog.product().id();
        return switch (rule) {
            case LimitRule limit -> product + " holds at most " + catalog.amount(limit.max(), limit.target());
            case MinimumRule minimum ->
                    product + " needs at least " + catalog.amount(minimum.min(), minimum.target());
            case RequiresRule requires -> "With " + requires.ifCount() + " or more "
                    + catalog.many(requires.ifTarget()) + ", the " + catalog.product().id() + " needs at least "
                    + catalog.amount(requires.needsCount(), requires.needsTarget());
            case ExcludesRule excludes -> product + " can't combine " + catalog.many(excludes.first())
                    + " with " + catalog.many(excludes.second());
        };
    }

    /** ", but you picked 3", and also what was added, so nobody is blamed for a part they didn't pick. */
    private String whatWasPicked(Catalog catalog, Configuration picked, Configuration current, Rule rule) {
        return switch (rule) {
            case LimitRule limit -> countsOf(catalog, picked, current, limit.target());
            case MinimumRule minimum -> countsOf(catalog, picked, current, minimum.target());
            case RequiresRule requires -> countsOf(catalog, picked, current, requires.needsTarget());
            case ExcludesRule excludes -> {
                List<String> added = Stream.of(excludes.first(), excludes.second())
                        .filter(target -> catalog.count(picked, target) == 0)
                        .map(catalog::many)
                        .toList();
                yield added.isEmpty() ? "" : ", but " + String.join(" and ", added) + " had to be added";
            }
        };
    }

    private String countsOf(Catalog catalog, Configuration picked, Configuration current, String target) {
        int pickedCount = catalog.count(picked, target);
        int added = catalog.count(current, target) - pickedCount;
        String sentence = ", but you picked " + pickedCount;
        return added == 0 ? sentence : sentence + " and " + added + (added == 1 ? " was" : " were") + " added";
    }

    /** The part this rule is short of, if the rule is broken and says what to add. */
    private Optional<Addition> missingPart(Catalog catalog, Configuration config, Rule rule) {
        return switch (rule) {
            case MinimumRule minimum when minimum.add() != null && isBroken(catalog, config, rule) ->
                    Optional.of(addition(catalog, config, rule, minimum.target(), minimum.min(), minimum.add()));
            case RequiresRule requires when requires.add() != null && isBroken(catalog, config, rule) ->
                    Optional.of(addition(
                            catalog, config, rule, requires.needsTarget(), requires.needsCount(), requires.add()));
            default -> Optional.empty();
        };
    }

    private Addition addition(
            Catalog catalog, Configuration config, Rule rule, String target, int needed, String usualPart) {
        // More of what the customer already has, if there is any. Otherwise the part the rule names.
        Part part = catalog.partsIn(target).stream()
                .filter(candidate -> config.count(candidate.id()) > 0)
                .findFirst()
                .orElseGet(() -> catalog.part(usualPart).orElseThrow());
        int quantity = needed - catalog.count(config, target);
        return new Addition(part.id(), quantity == 1 ? part.one() : part.many(), quantity,
                describe(catalog, rule) + ".");
    }

    private Configuration withAdded(Configuration config, Addition addition) {
        Map<String, Integer> parts = new HashMap<>(config.parts());
        parts.merge(addition.part(), addition.quantity(), Integer::sum);
        return new Configuration(config.product(), parts);
    }
}
