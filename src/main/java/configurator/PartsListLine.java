package configurator;

import com.fasterxml.jackson.annotation.JsonProperty;

/** One line of the list manufacturing builds from. {@code added} says how many the customer didn't pick. */
public record PartsListLine(int line, String part, String name, int quantity, int added, long unitPriceCents) {

    @JsonProperty
    public long totalCents() {
        return quantity * unitPriceCents;
    }
}
