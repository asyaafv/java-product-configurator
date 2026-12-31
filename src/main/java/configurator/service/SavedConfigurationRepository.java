package configurator.service;

import configurator.ConfigurationResult;
import configurator.PartsListLine;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Saves valid configurations and reads them back. */
@Repository
public class SavedConfigurationRepository {

    private final JdbcClient jdbc;

    public SavedConfigurationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public UUID save(ConfigurationResult result) {
        if (!result.valid()) {
            throw new IllegalArgumentException("Only a valid configuration can be saved.");
        }
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into saved_configuration (id, product_id) values (?, ?)")
                .params(id, result.product())
                .update();
        for (PartsListLine line : result.partsList()) {
            jdbc.sql("""
                            insert into saved_line
                                (configuration_id, line, part_id, name, quantity, added, unit_price_cents)
                            values (?, ?, ?, ?, ?, ?, ?)""")
                    .params(id, line.line(), line.part(), line.name(), line.quantity(), line.added(),
                            line.unitPriceCents())
                    .update();
        }
        return id;
    }

    @Transactional(readOnly = true)
    public Optional<SavedConfiguration> find(UUID id) {
        List<PartsListLine> lines = jdbc.sql("""
                        select line, part_id, name, quantity, added, unit_price_cents
                        from saved_line where configuration_id = ? order by line""")
                .param(id)
                .query((row, n) -> new PartsListLine(row.getInt("line"), row.getString("part_id"),
                        row.getString("name"), row.getInt("quantity"), row.getInt("added"),
                        row.getLong("unit_price_cents")))
                .list();
        long total = lines.stream().mapToLong(PartsListLine::totalCents).sum();

        return jdbc.sql("select product_id, created_at from saved_configuration where id = ?")
                .param(id)
                .query((row, n) -> new SavedConfiguration(id, row.getString("product_id"),
                        row.getObject("created_at", OffsetDateTime.class).toInstant(), lines, total))
                .optional();
    }
}
