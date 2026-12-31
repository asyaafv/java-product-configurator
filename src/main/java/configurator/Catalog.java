package configurator;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Everything known about one product: its parts, how they are grouped, and the rules. */
public record Catalog(Product product, List<Category> categories, List<Part> parts, List<Rule> rules) {

    /** Refuses data that contradicts itself, so a mistake shows up at startup and not in an order. */
    public Catalog {
        categories = List.copyOf(categories);
        parts = List.copyOf(parts);
        rules = List.copyOf(rules);

        Set<String> ids = new HashSet<>();
        for (Category category : categories) {
            require(ids.add(category.id()), "ID used twice: " + category.id());
        }
        for (Part part : parts) {
            require(categories.stream().anyMatch(category -> category.id().equals(part.category())),
                    "Unknown category " + part.category() + " for part " + part.id());
            require(ids.add(part.id()), "ID used twice: " + part.id());
        }
        for (Rule rule : rules) {
            targetsOf(rule).forEach(target -> require(ids.contains(target), "Unknown target " + target + " in " + rule));
            // The engine keeps adding until nothing is missing, so a part that doesn't help would never end.
            switch (rule) {
                case MinimumRule minimum -> requireUsefulPart(parts, minimum.add(), minimum.target(), rule);
                case RequiresRule requires -> requireUsefulPart(parts, requires.add(), requires.needsTarget(), rule);
                case LimitRule limit -> { }
                case ExcludesRule excludes -> { }
            }
        }
    }

    public Optional<Part> part(String id) {
        return parts.stream().filter(part -> part.id().equals(id)).findFirst();
    }

    /** The parts a target stands for: a single part, or every part in a category. */
    public List<Part> partsIn(String target) {
        return parts.stream()
                .filter(part -> part.id().equals(target) || part.category().equals(target))
                .toList();
    }

    /** How many of a target the configuration has. For a category, that's the total of all its parts. */
    public int count(Configuration config, String target) {
        return partsIn(target).stream().mapToInt(part -> config.count(part.id())).sum();
    }

    /** "1 processor" or "2 processors", but "2 x 1600 W power supplies", so two numbers never touch. */
    public String amount(int count, String target) {
        String name = count == 1 ? one(target) : many(target);
        return count + (Character.isDigit(name.charAt(0)) ? " x " : " ") + name;
    }

    public String many(String target) {
        return part(target).map(Part::many).orElseGet(() -> category(target).many());
    }

    private String one(String target) {
        return part(target).map(Part::one).orElseGet(() -> category(target).one());
    }

    private Category category(String id) {
        return categories.stream().filter(category -> category.id().equals(id)).findFirst().orElseThrow();
    }

    private static Stream<String> targetsOf(Rule rule) {
        return switch (rule) {
            case LimitRule limit -> Stream.of(limit.target());
            case MinimumRule minimum -> Stream.of(minimum.target());
            case RequiresRule requires -> Stream.of(requires.ifTarget(), requires.needsTarget());
            case ExcludesRule excludes -> Stream.of(excludes.first(), excludes.second());
        };
    }

    private static void requireUsefulPart(List<Part> parts, String add, String target, Rule rule) {
        require(add == null || parts.stream().anyMatch(part -> part.id().equals(add)
                        && (part.id().equals(target) || part.category().equals(target))),
                "Adding " + add + " wouldn't satisfy " + rule);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException("Bad catalog. " + message);
        }
    }
}
