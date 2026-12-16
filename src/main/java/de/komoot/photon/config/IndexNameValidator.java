package de.komoot.photon.config;

import com.beust.jcommander.IParameterValidator;
import com.beust.jcommander.ParameterException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class IndexNameValidator implements IParameterValidator {
    @Override
    public void validate(String name, String value) throws ParameterException {
        if (value.isEmpty() || value.getBytes(StandardCharsets.UTF_8).length > 255
                || !value.equals(value.toLowerCase(Locale.ROOT))
                || value.equals(".") || value.equals("..")
                || value.startsWith("-") || value.startsWith("_") || value.startsWith("+")
                || value.chars().anyMatch(c -> Character.isWhitespace(c)
                        || "\\/*?\"<>|,#:".indexOf(c) >= 0)) {
            throw new ParameterException(name + " must be a valid, concrete OpenSearch index name: " + value);
        }
    }
}
