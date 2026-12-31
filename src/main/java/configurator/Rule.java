package configurator;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * Any kind of rule. A rule is only data; {@link RuleEngine} knows what each kind means.
 *
 * <p>"sealed" means these are the only kinds, so the code won't compile if the engine forgets one.
 * In JSON, the "kind" field says which one it is.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
@JsonSubTypes({
        @JsonSubTypes.Type(value = LimitRule.class, name = "limit"),
        @JsonSubTypes.Type(value = MinimumRule.class, name = "minimum"),
        @JsonSubTypes.Type(value = RequiresRule.class, name = "requires"),
        @JsonSubTypes.Type(value = ExcludesRule.class, name = "excludes")
})
public sealed interface Rule permits LimitRule, MinimumRule, RequiresRule, ExcludesRule {
}
