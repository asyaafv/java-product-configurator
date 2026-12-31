package configurator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RuleEngineTest {

    private static final Rule AT_MOST_TWO_PROCESSORS = new LimitRule("processors", 2);
    private static final Rule TWO_PROCESSORS_NEED_TWO_SUPPLIES =
            new RequiresRule("processors", 2, "power", 2, "PSU-A");

    private final RuleEngine engine = new RuleEngine();

    private List<String> check(Map<String, Integer> parts, Rule... rules) {
        return engine.check(TestCatalog.with(rules), new Configuration("T1", parts));
    }

    private RuleEngine.Completion complete(Map<String, Integer> parts, Rule... rules) {
        return engine.complete(TestCatalog.with(rules), new Configuration("T1", parts));
    }

    // Limit

    @Test
    void limitAcceptsExactlyTheLimit() {
        assertEquals(List.of(), check(Map.of("CPU-A", 2), AT_MOST_TWO_PROCESSORS));
    }

    @Test
    void limitExplainsWhenThereAreTooMany() {
        assertEquals(List.of("The T1 holds at most 2 processors, but you picked 3."),
                check(Map.of("CPU-A", 3), AT_MOST_TWO_PROCESSORS));
    }

    @Test
    void limitOnACategoryCountsAllItsParts() {
        assertEquals(List.of("The T1 holds at most 2 processors, but you picked 3."),
                check(Map.of("CPU-A", 2, "CPU-B", 1), AT_MOST_TWO_PROCESSORS));
    }

    @Test
    void limitOnOnePartIgnoresTheRestOfItsCategory() {
        assertEquals(List.of("The T1 holds at most 1 big processor, but you picked 2."),
                check(Map.of("CPU-A", 5, "CPU-B", 2), new LimitRule("CPU-B", 1)));
    }

    // Minimum

    @Test
    void minimumAcceptsExactlyEnough() {
        assertEquals(List.of(), check(Map.of("CPU-B", 1), new MinimumRule("processors", 1, null)));
    }

    @Test
    void minimumExplainsWhenThereAreNone() {
        assertEquals(List.of("The T1 needs at least 1 processor, but you picked 0."),
                check(Map.of(), new MinimumRule("processors", 1, null)));
    }

    // Requires

    @Test
    void requiresAcceptsExactlyEnough() {
        assertEquals(List.of(), check(Map.of("CPU-A", 2, "PSU-A", 2), TWO_PROCESSORS_NEED_TWO_SUPPLIES));
    }

    @Test
    void requiresExplainsWhenThereAreTooFew() {
        assertEquals(
                List.of("With 2 or more processors, the T1 needs at least 2 power supplies, but you picked 1."),
                check(Map.of("CPU-A", 2, "PSU-A", 1), TWO_PROCESSORS_NEED_TWO_SUPPLIES));
    }

    @Test
    void requiresDoesNotApplyBelowTheTrigger() {
        assertEquals(List.of(), check(Map.of("CPU-A", 1), TWO_PROCESSORS_NEED_TWO_SUPPLIES));
    }

    @Test
    void requiresStillAppliesAboveTheTrigger() {
        assertEquals(1, check(Map.of("CPU-A", 3, "PSU-A", 1), TWO_PROCESSORS_NEED_TWO_SUPPLIES).size());
    }

    // Excludes

    @Test
    void excludesAcceptsEitherPartAlone() {
        Rule rule = new ExcludesRule("PSU-A", "PSU-B");
        assertEquals(List.of(), check(Map.of("PSU-A", 2), rule));
        assertEquals(List.of(), check(Map.of("PSU-B", 2), rule));
    }

    @Test
    void excludesExplainsWhenBothArePicked() {
        assertEquals(List.of("The T1 can't combine small supplies with big supplies."),
                check(Map.of("PSU-A", 1, "PSU-B", 1), new ExcludesRule("PSU-A", "PSU-B")));
    }

    @Test
    void reportsEveryBrokenRuleInRuleOrder() {
        assertEquals(
                List.of(
                        "The T1 holds at most 2 processors, but you picked 3.",
                        "With 2 or more processors, the T1 needs at least 2 power supplies, but you picked 0."),
                check(Map.of("CPU-A", 3), AT_MOST_TWO_PROCESSORS, TWO_PROCESSORS_NEED_TWO_SUPPLIES));
    }

    // Adding required parts

    @Test
    void addsOnlyWhatIsMissingAndSaysWhy() {
        RuleEngine.Completion result = complete(Map.of("CPU-A", 2, "PSU-A", 1), TWO_PROCESSORS_NEED_TWO_SUPPLIES);

        assertEquals(Map.of("CPU-A", 2, "PSU-A", 2), result.configuration().parts());
        assertEquals(
                List.of(new Addition("PSU-A", "small supply", 1,
                        "With 2 or more processors, the T1 needs at least 2 power supplies.")),
                result.additions());
        assertEquals(List.of(), result.problems());
    }

    @Test
    void addsNothingWhenNothingIsMissing() {
        assertEquals(List.of(),
                complete(Map.of("CPU-A", 2, "PSU-A", 2), TWO_PROCESSORS_NEED_TWO_SUPPLIES).additions());
    }

    @Test
    void addsMoreOfThePartTheCustomerAlreadyPicked() {
        assertEquals(Map.of("CPU-A", 2, "PSU-B", 2),
                complete(Map.of("CPU-A", 2, "PSU-B", 1), TWO_PROCESSORS_NEED_TWO_SUPPLIES).configuration().parts());
    }

    @Test
    void anAddedPartCanSetOffAnEarlierRule() {
        // The fan rule comes first, so one pass isn't enough: the controller is added after it was checked.
        Rule controllerNeedsFan = new RequiresRule("CTRL", 1, "FAN", 1, "FAN");
        Rule bigProcessorNeedsController = new RequiresRule("CPU-B", 1, "CTRL", 1, "CTRL");

        assertEquals(Map.of("CPU-B", 1, "CTRL", 1, "FAN", 1),
                complete(Map.of("CPU-B", 1), controllerNeedsFan, bigProcessorNeedsController)
                        .configuration().parts());
    }

    @Test
    void rulesThatNeedEachOtherStillFinish() {
        assertEquals(Map.of("CTRL", 1, "FAN", 1),
                complete(Map.of("CTRL", 1),
                        new RequiresRule("CTRL", 1, "FAN", 1, "FAN"),
                        new RequiresRule("FAN", 1, "CTRL", 1, "CTRL")).configuration().parts());
    }

    @Test
    void saysSoWhenAnAddedPartBreaksALimit() {
        RuleEngine.Completion result = complete(Map.of("CPU-B", 1),
                new RequiresRule("CPU-B", 1, "CTRL", 1, "CTRL"), new LimitRule("adapters", 0));

        assertEquals(1, result.additions().size());
        assertEquals(List.of("The T1 holds at most 0 adapters, but you picked 0 and 1 was added."),
                result.problems());
    }

    @Test
    void leavesAProblemWhenTheRuleNamesNoPartToAdd() {
        RuleEngine.Completion result = complete(Map.of(), new MinimumRule("processors", 1, null));

        assertEquals(List.of(), result.additions());
        assertEquals(List.of("The T1 needs at least 1 processor, but you picked 0."), result.problems());
    }
}
