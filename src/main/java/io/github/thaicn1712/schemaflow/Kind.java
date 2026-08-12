package io.github.thaicn1712.schemaflow;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * The small, closed set of value shapes {@link TableSchema} can check a column against — the
 * Java stand-in for Polars' much larger {@code DataType} enum. A {@code List<Map<String,
 * Object>>} row only ever carries JSON/CSV/JDBC-shaped scalars, so four kinds cover it.
 */
public enum Kind {
    STRING,
    LONG,
    DOUBLE,
    BOOLEAN;

    /**
     * The {@link Kind} of a present, non-{@code null} cell value.
     *
     * @throws IllegalArgumentException if {@code value}'s runtime type isn't one this library
     *     can classify — a {@link String}, an integral {@link Number} ({@code Long}, {@code
     *     Integer}, {@code Short}, {@code Byte}, {@link BigInteger}), a floating-point {@link
     *     Number} ({@code Double}, {@code Float}, {@link BigDecimal}), or a {@link Boolean}.
     *     This is the one thing {@link TableSchema#validate} lets escape as an exception rather
     *     than a report entry: it means the caller's row data isn't the JSON/CSV/JDBC-shaped
     *     scalars this library is built for, not a validation result.
     */
    static Kind of(Object value) {
        if (value instanceof String) {
            return STRING;
        }
        if (value instanceof Long
                || value instanceof Integer
                || value instanceof Short
                || value instanceof Byte
                || value instanceof BigInteger) {
            return LONG;
        }
        if (value instanceof Double || value instanceof Float || value instanceof BigDecimal) {
            return DOUBLE;
        }
        if (value instanceof Boolean) {
            return BOOLEAN;
        }
        throw new IllegalArgumentException("cannot infer a Kind for value of type " + value.getClass().getName());
    }
}
