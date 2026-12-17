package de.komoot.photon;

import de.komoot.photon.opensearch.PhotonIndex;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class PhotonIndexIntegrationTest extends ESBaseTester {
    @Test
    void recreatesOnlyConfiguredIndex(@TempDir Path dataDirectory) throws IOException {
        setUpES(dataDirectory);
        var client = getServer().getClient();
        String otherIndex = PhotonIndex.NAME.equals("other-index") ? "another-index" : "other-index";
        client.indices().create(c -> c.index(otherIndex));

        getServer().recreateIndex(getProperties());

        assertThat(client.indices().exists(e -> e.index(PhotonIndex.NAME)).value()).isTrue();
        assertThat(client.indices().exists(e -> e.index(otherIndex)).value()).isTrue();
        assertThat(getServer().loadFromDatabase()).isNotNull();
    }
}
