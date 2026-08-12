package io.github.thaicn1712.schemaflow;

/** A column {@link TableSchema} declared a {@link Kind} for, whose actual value type disagreed. */
public record DtypeMismatch(String column, Kind expected, Kind actual) {}
