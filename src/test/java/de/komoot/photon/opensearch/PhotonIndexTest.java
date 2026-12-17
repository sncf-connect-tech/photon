package de.komoot.photon.opensearch;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class PhotonIndexTest {
    @Test
    void defaultsToPhoton() {
        assertThat(PhotonIndex.indexName(null)).isEqualTo("photon");
    }

    @Test
    void usesConfiguredIndex() {
        assertThat(PhotonIndex.indexName("photon-france")).isEqualTo("photon-france");
        assertThat(PhotonIndex.NAME).isEqualTo(PhotonIndex.indexName(System.getenv("PHOTON_INDEX_NAME")));
    }

    @Test
    void rejectsIndexPatternsAndEmptyNames() {
        for (String name : new String[]{"", " ", "_all", "*", "photon-*", "photon-?",
                "photon,other", "-photon", "+photon", "<photon-{now/d}>", "photon other"}) {
            assertThatIllegalArgumentException()
                    .as("index name %s", name)
                    .isThrownBy(() -> PhotonIndex.indexName(name))
                    .withMessageContaining("PHOTON_INDEX_NAME");
        }
    }
}
