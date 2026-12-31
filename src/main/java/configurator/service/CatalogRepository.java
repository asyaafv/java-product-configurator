package configurator.service;

import configurator.Catalog;
import configurator.Category;
import configurator.Part;
import configurator.Product;
import configurator.Rule;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Stores the catalog in PostgreSQL and reads it back. */
@Repository
public class CatalogRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public CatalogRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** Swaps in a new catalog. It all changes at once, or not at all, and anything not in it is removed. */
    @Transactional
    public void replace(Catalog catalog) {
        Product product = catalog.product();
        // Two copies of the service starting together take turns. Reading isn't blocked.
        jdbc.sql("lock table product in share row exclusive mode").update();
        jdbc.sql("delete from product").update();
        jdbc.sql("insert into product (id, name, base_price_cents) values (?, ?, ?)")
                .params(product.id(), product.name(), product.basePriceCents())
                .update();

        int position = 0;
        for (Category category : catalog.categories()) {
            jdbc.sql("insert into category (product_id, id, position, one, many) values (?, ?, ?, ?, ?)")
                    .params(product.id(), category.id(), position++, category.one(), category.many())
                    .update();
        }
        position = 0;
        for (Part part : catalog.parts()) {
            jdbc.sql("""
                            insert into part (product_id, id, category_id, position, one, many, price_cents)
                            values (?, ?, ?, ?, ?, ?, ?)""")
                    .params(product.id(), part.id(), part.category(), position++, part.one(), part.many(),
                            part.priceCents())
                    .update();
        }
        position = 0;
        for (Rule rule : catalog.rules()) {
            jdbc.sql("insert into rule (product_id, position, definition) values (?, ?, ?::jsonb)")
                    .params(product.id(), position++, json.writerFor(Rule.class).writeValueAsString(rule))
                    .update();
        }
    }

    /** All four queries see the same moment, so a catalog can't be half old and half new. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Catalog> find(String productId) {
        return jdbc.sql("select id, name, base_price_cents from product where id = ?")
                .param(productId)
                .query((row, n) -> new Product(
                        row.getString("id"), row.getString("name"), row.getLong("base_price_cents")))
                .optional()
                .map(product -> new Catalog(product, categories(productId), parts(productId), rules(productId)));
    }

    private List<Category> categories(String productId) {
        return jdbc.sql("select id, one, many from category where product_id = ? order by position")
                .param(productId)
                .query((row, n) -> new Category(row.getString("id"), row.getString("one"), row.getString("many")))
                .list();
    }

    private List<Part> parts(String productId) {
        return jdbc.sql("""
                        select id, category_id, one, many, price_cents
                        from part where product_id = ? order by position""")
                .param(productId)
                .query((row, n) -> new Part(row.getString("id"), row.getString("category_id"),
                        row.getString("one"), row.getString("many"), row.getLong("price_cents")))
                .list();
    }

    private List<Rule> rules(String productId) {
        return jdbc.sql("select definition from rule where product_id = ? order by position")
                .param(productId)
                .query((row, n) -> json.readValue(row.getString("definition"), Rule.class))
                .list();
    }
}
