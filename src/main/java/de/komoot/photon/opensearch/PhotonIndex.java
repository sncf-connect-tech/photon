package de.komoot.photon.opensearch;

public class PhotonIndex {
    public static final String NAME = indexName(System.getenv("PHOTON_INDEX_NAME"));
    public static final String META_DB_PROPERTIES = "PhotonProperties";

    private PhotonIndex() {
    }

    static String indexName(String configuredName) {
        if (configuredName == null) {
            return "photon";
        }
        if (configuredName.isBlank() || configuredName.equals("_all")
                || configuredName.startsWith("-") || configuredName.startsWith("+")
                || configuredName.chars().anyMatch(c -> Character.isWhitespace(c)
                        || c == '*' || c == '?' || c == ',' || c == '<' || c == '>')) {
            throw new IllegalArgumentException("PHOTON_INDEX_NAME must be a single OpenSearch index name");
        }
        return configuredName;
    }
}
