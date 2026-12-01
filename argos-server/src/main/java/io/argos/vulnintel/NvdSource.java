package io.argos.vulnintel;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * NVD, API CVE 2.0 : {@code GET <url>?cveId=<CVE>}. Retient description, score et sévérité CVSS.
 *
 * <p>Le débit est borné par requête ({@link LimiteurNvd}, COL-16). La clé d'API facultative
 * ({@code argos.sources.nvd.api-key}) part dans l'en-tête {@code apiKey} et relève la limite ; c'est un secret : elle
 * n'entre dans aucun journal ni message d'exception.
 */
@ApplicationScoped
public class NvdSource implements SourceADebitBorne {

    private static final Logger LOG = Logger.getLogger(NvdSource.class);

    private static final String EN_TETE_CLE = "apiKey";

    /** Une valeur d'en-tête admise : le client JDK refuse les autres avec un message qui les recopie. */
    private static final Pattern CLE_ADMISE = Pattern.compile("[\\x21-\\x7E]+");

    @Inject
    EnrichmentHttp http;

    @Inject
    Clock horloge;

    @ConfigProperty(name = "argos.sources.nvd.url")
    String url;

    @ConfigProperty(name = "argos.sources.nvd.api-key")
    Optional<String> cleConfiguree = Optional.empty();

    private Map<String, String> enTetes = Map.of();
    private LimiteurNvd limiteur;

    @PostConstruct
    void preparer() {
        Optional<String> cle = cleConfiguree.map(String::strip).filter(valeur -> !valeur.isEmpty());
        if (cle.isPresent() && !CLE_ADMISE.matcher(cle.get()).matches()) {
            LOG.warn("clé d'API NVD ignorée : seuls les caractères ASCII visibles sont admis");
            cle = Optional.empty();
        }
        enTetes = cle.map(valeur -> Map.of(EN_TETE_CLE, valeur)).orElse(Map.of());
        limiteur = new LimiteurNvd(horloge, cle.isPresent() ? LimiteurNvd.AVEC_CLE : LimiteurNvd.SANS_CLE);
    }

    @Override
    public Optional<Instant> reserver() {
        return limiteur.reserver();
    }

    @Override
    public String id() {
        return "NVD";
    }

    @Override
    public List<Finding> lookup(String cve) {
        return http.getJson(URI.create(url + "?cveId=" + cve), enTetes).map(root -> {
            JsonNode vulns = root.path("vulnerabilities");
            if (!vulns.isArray() || vulns.isEmpty()) {
                return List.<Finding>of();
            }
            JsonNode item = vulns.get(0).path("cve");
            ObjectNode data = EnrichmentHttp.MAPPER.createObjectNode();
            data.put("published", item.path("published").asText(null));
            data.put("lastModified", item.path("lastModified").asText(null));
            for (JsonNode description : item.path("descriptions")) {
                if ("en".equals(description.path("lang").asText())) {
                    data.put("description", description.path("value").asText());
                }
            }
            JsonNode metrics = item.path("metrics");
            for (String key : List.of("cvssMetricV40", "cvssMetricV31", "cvssMetricV30", "cvssMetricV2")) {
                JsonNode metric = metrics.path(key);
                if (metric.isArray() && !metric.isEmpty()) {
                    JsonNode cvss = metric.get(0).path("cvssData");
                    data.put("cvssVersion", cvss.path("version").asText(null));
                    data.put("baseScore", cvss.path("baseScore").asDouble());
                    data.put("baseSeverity", cvss.path("baseSeverity").asText(metric.get(0).path("baseSeverity").asText(null)));
                    break;
                }
            }
            return List.of(new Finding(cve, data));
        }).orElse(List.of());
    }
}
