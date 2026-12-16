package de.komoot.photon;

import de.komoot.photon.analyzer.config.AnalyzerConfig;
import de.komoot.photon.cli.Commands;
import de.komoot.photon.cli.PhotonCli;
import de.komoot.photon.metrics.MetricsConfig;
import de.komoot.photon.nominatim.model.AddressType;
import de.komoot.photon.query.ReverseRequest;
import de.komoot.photon.query.SimpleSearchRequest;
import de.komoot.photon.query.StructuredSearchRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class PhotonIndexConfigTest extends ESBaseTester {
    @Test
    void cliUsesDefaultAndAcceptsIndexForDatabaseCommands() {
        PhotonCli defaults = new PhotonCli();
        assertThat(defaults.parse(new String[]{"serve"})).isEqualTo(Commands.CMD_SERVE);
        assertThat(defaults.getPhotonDBConfig().getIndexName()).isEqualTo("photon");

        for (String command : List.of("import", "update", "serve")) {
            PhotonCli cli = new PhotonCli();
            assertThat(cli.parse(new String[]{command, "-index-name", "places-v2"})).isNotNull();
            assertThat(cli.getPhotonDBConfig().getIndexName()).isEqualTo("places-v2");
        }

        PhotonCli legacy = new PhotonCli();
        assertThat(legacy.parse(new String[]{"-index-name", "places-v2"})).isNotNull();
        assertThat(legacy.getPhotonDBConfig().getIndexName()).isEqualTo("places-v2");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "*", "_all", "places,other", "Places", "../other", "places?", "-places"})
    void cliRejectsInvalidOrMultipleIndexNames(String indexName) {
        PhotonCli cli = new PhotonCli();
        assertThat(cli.parse(new String[]{"import", "-index-name", indexName})).isNull();
    }

    @Test
    void customIndexIsUsedForImportUpdateSearchAndMetrics(@TempDir Path dataDirectory) throws IOException {
        setUpES(dataDirectory);
        setupDocs(new PhotonDoc("other", "N", 1, "place", "city"),
                new PhotonDoc("another", "N", 2, "place", "city"));

        PhotonCli cli = new PhotonCli();
        assertThat(cli.parse(new String[]{"import", "-index-name", "places-v2",
                "-transport-addresses", "127.0.0.1:" + getTestServer().getHttpPort()}))
                .isEqualTo(Commands.CMD_IMPORT);
        Server custom = new Server(cli.getPhotonDBConfig(), true);
        try {
            DatabaseProperties properties = new DatabaseProperties();
            custom.recreateIndex(properties, List.of("lowercase", "asciifolding", "german_normalization"));
            assertThat(getServer().getClient().count(c -> c.index("photon")).count()).isEqualTo(2);
            assertThat(custom.loadFromDatabase().getLanguages()).isEqualTo(properties.getLanguages());

            PhotonDoc doc = new PhotonDoc("123", "N", 123, "place", "city")
                    .names(makeDocNames("name", "Berlin"))
                    .centroid(makePoint(13.4, 52.5))
                    .countryCode("DE")
                    .importance(1.0)
                    .addressType(AddressType.CITY);
            var importer = custom.createImporter(properties, AnalyzerConfig.createDefault(), 1, true);
            importer.add(List.of(doc));
            importer.finish();
            custom.refreshIndexes();

            SimpleSearchRequest simple = new SimpleSearchRequest();
            simple.setQuery("berlin");
            assertThat(custom.createSearchHandler(cli.getApiServerConfig(), properties, null).search(simple))
                    .hasSize(1);
            StructuredSearchRequest structured = new StructuredSearchRequest();
            structured.setCity("Berlin");
            assertThat(custom.createStructuredSearchHandler(5).search(structured)).hasSize(1);
            assertThat(custom.createReverseHandler(5).search(new ReverseRequest(makePoint(13.4, 52.5))))
                    .hasSize(1);

            var updater = custom.createUpdater(properties, AnalyzerConfig.createDefault());
            updater.addOrUpdate(List.of(doc.houseNumber("42")));
            updater.finish();
            assertThat(custom.getClient().get(g -> g.index("places-v2").id("123"),
                    de.komoot.photon.opensearch.OpenSearchResult.class).source().get("housenumber"))
                    .isEqualTo("42");

            var registry = MetricsConfig.setupMetrics("prometheus", custom.getClient(), custom.getIndexName())
                    .getRegistry();
            assertThat(registry.find("opensearch.documents.count").tag("index", "places-v2").gauge().value())
                    .isEqualTo(1);
            assertThat(registry.find("opensearch.documents.count").tag("index", "photon").gauge()).isNull();
            custom.recreateIndex(properties, List.of("lowercase", "asciifolding", "german_normalization"));
            assertThat(custom.getClient().count(c -> c.index("places-v2")).count()).isZero();
            assertThat(getServer().getClient().count(c -> c.index("photon")).count()).isEqualTo(2);
        } finally {
            custom.shutdown();
        }
    }
}
