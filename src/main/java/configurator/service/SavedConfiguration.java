package configurator.service;

import configurator.PartsListLine;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A valid configuration as it was on the day it was saved, with that day's prices. */
public record SavedConfiguration(
        UUID id, String product, Instant createdAt, List<PartsListLine> partsList, long totalCents) {
}
