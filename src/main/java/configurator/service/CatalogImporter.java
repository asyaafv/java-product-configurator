package configurator.service;

import configurator.Catalog;
import configurator.JsonFiles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/** Copies the catalog file into the database at startup, before the service takes any requests. */
@Component
class CatalogImporter implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(CatalogImporter.class);

    private final CatalogRepository catalogs;

    CatalogImporter(CatalogRepository catalogs) {
        this.catalogs = catalogs;
    }

    @Override
    public void afterPropertiesSet() {
        Catalog catalog = JsonFiles.marigold();
        catalogs.replace(catalog);
        log.info("Loaded {}: {} parts, {} rules",
                catalog.product().name(), catalog.parts().size(), catalog.rules().size());
    }
}
