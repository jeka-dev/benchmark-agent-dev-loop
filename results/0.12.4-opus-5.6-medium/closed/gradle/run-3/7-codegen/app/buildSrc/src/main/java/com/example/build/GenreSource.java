package com.example.build;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Writes the Java source of the Genre enum. */
final class GenreSource {

    private static final String TEMPLATE = """
            package %s;

            /** Generated from catalog/genres.json by the build: do not edit. */
            public enum Genre {

            %s;

                private final String label;
                private final int shelf;
                private final boolean restricted;
                private final Integer minAge;

                Genre(String label, int shelf, boolean restricted, Integer minAge) {
                    this.label = label;
                    this.shelf = shelf;
                    this.restricted = restricted;
                    this.minAge = minAge;
                }

                public String getCode() {
                    return name();
                }

                public String getLabel() {
                    return label;
                }

                public int getShelf() {
                    return shelf;
                }

                /** False when the file does not say. */
                public boolean isRestricted() {
                    return restricted;
                }

                /** Null when there is no minimum age. */
                public Integer getMinAge() {
                    return minAge;
                }
            }
            """;

    private GenreSource() {
    }

    static String of(String packageName, JsonNode genres) {
        List<String> constants = new ArrayList<>();
        for (JsonNode genre : genres) {
            constants.add("    %s(%s, %s, %s, %s)".formatted(
                    genre.get("code").asString(),
                    stringLiteral(genre.get("label").asString()),
                    integer(genre.get("shelf")),
                    genre.path("restricted").asBoolean(false),
                    genre.has("minAge") ? integer(genre.get("minAge")) : "null"));
        }
        return TEMPLATE.formatted(packageName, String.join(",\n", constants));
    }

    /** For JSON Schema, 12.0 is an integer too. */
    private static int integer(JsonNode number) {
        return number.decimalValue().intValueExact();
    }

    /** Only emits ASCII, so the result does not depend on the encoding used by the compiler. */
    private static String stringLiteral(String value) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < ' ') {
                // Not a unicode escape: those are decoded first, and a line break would end the literal.
                literal.append("\\%03o".formatted((int) c));
            } else if (c < 127) {
                literal.append(c);
            } else {
                literal.append("\\u%04x".formatted((int) c));
            }
        }
        return literal.append('"').toString();
    }
}
