package configurator.service;

import configurator.Catalog;
import configurator.Configuration;
import configurator.ConfigurationResult;
import configurator.Configurator;
import configurator.InvalidConfigurationException;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ConfigurationController {

    private final Configurator configurator = new Configurator();
    private final CatalogRepository catalogs;
    private final SavedConfigurationRepository saved;

    ConfigurationController(CatalogRepository catalogs, SavedConfigurationRepository saved) {
        this.catalogs = catalogs;
        this.saved = saved;
    }

    /** What can be picked, and the rules. */
    @GetMapping("/products/{id}")
    ResponseEntity<Catalog> product(@PathVariable String id) {
        return ResponseEntity.of(catalogs.find(id));
    }

    /** Checks without saving. "Not valid" is a normal answer to this question, so it's still a 200. */
    @PostMapping("/configurations/check")
    ConfigurationResult check(@RequestBody Configuration picked) {
        return configure(picked);
    }

    /** Saves a valid configuration. One that isn't valid comes back as a 422 with the reasons. */
    @PostMapping("/configurations")
    ResponseEntity<?> save(@RequestBody Configuration picked) {
        ConfigurationResult result = configure(picked);
        if (!result.valid()) {
            return ResponseEntity.unprocessableContent().body(result);
        }
        UUID id = saved.save(result);
        return ResponseEntity.created(URI.create("/api/configurations/" + id)).body(saved.find(id).orElseThrow());
    }

    @GetMapping("/configurations/{id}")
    ResponseEntity<SavedConfiguration> read(@PathVariable UUID id) {
        return ResponseEntity.of(saved.find(id));
    }

    private ConfigurationResult configure(Configuration picked) {
        Catalog catalog = catalogs.find(picked.product())
                .orElseThrow(() -> new InvalidConfigurationException("Unknown product: " + picked.product() + "."));
        return configurator.configure(catalog, picked);
    }

    /** Spring looks inside wrapped exceptions too, so this also covers a bad quantity found while reading JSON. */
    @ExceptionHandler
    ProblemDetail invalid(InvalidConfigurationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}
