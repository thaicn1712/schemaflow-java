package io.github.thaicn1712.schemaflow;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A declarative schema for a whole row table: which columns must exist, their {@link Kind},
 * and per-column checks. Validates {@code List<Map<String, Object>>} — a list of row-records,
 * the shape tabular data actually has in Java without a heavyweight columnar dependency (rows
 * decoded from JSON, CSV, or a JDBC {@code ResultSet}) — where the Rust original validates a
 * Polars {@code DataFrame}.
 *
 * <p>Build with {@link #create} and {@link #column}, both mutating and returning the receiver
 * for chaining, then call {@link #validate}.
 */
public final class TableSchema {
    private final List<ColumnSchema> columns = new ArrayList<>();

    private TableSchema() {}

    public static TableSchema create() {
        return new TableSchema();
    }

    public TableSchema column(ColumnSchema c) {
        columns.add(c);
        return this;
    }

    /**
     * Checks {@code rows} against every declared column's {@link Kind} and rules, in the order
     * columns were declared. Never throws for a validation failure — a missing column, a dtype
     * mismatch, and every failing check are all reported on the returned {@link
     * ValidationReport}, not raised as exceptions. (The one exception to that: see the {@code
     * @throws} below — a value this library cannot classify at all is a shape bug in the
     * caller's data, not a validation result, so it is allowed to propagate.)
     *
     * <p>For each declared column, in order:
     *
     * <ol>
     *   <li>if no row's map contains the column's key at all, the column is recorded in {@link
     *       ValidationReport#missingColumns()} and none of its rules run;
     *   <li>otherwise, if a {@link Kind} was declared for the column, its actual kind is
     *       inferred (see below); if that disagrees with the declared kind, a {@link
     *       DtypeMismatch} is recorded and none of the column's rules run;
     *   <li>otherwise every check the column declared runs against every row, and each check
     *       with at least one failing row becomes one {@link CheckFailure} carrying the number
     *       of rows that failed it.
     * </ol>
     *
     * <p><b>Dtype inference — the one real semantic difference from the Rust original.</b> A
     * Polars {@code DataFrame} column has one static type shared by every row, so the Rust
     * crate reads it straight off the frame's schema. A {@code List<Map<String, Object>>} has
     * no such thing — each row is free to carry a different shape — so this port infers a
     * column's actual {@link Kind} from the first row whose map contains that key with a
     * non-{@code null} value. If the key is never present with a non-{@code null} value (either
     * the column is entirely absent — already handled by the missing-column case above — or
     * every row that has the key maps it to {@code null}), there is no value to infer a type
     * from, so dtype checking is skipped for that column rather than guessed at; the column's
     * checks still run (and {@link ColumnSchema#notNull()}, if declared, will catch the nulls).
     * This is the same adaptation the Go port of this library documents for the identical
     * problem.
     *
     * <p>A key entirely absent from a row and a key present with a {@code null} value are
     * treated alike by {@link ColumnSchema#notNull()} — from a row's point of view there is no
     * value either way — but only a present, non-{@code null} value of the wrong type can ever
     * trigger a {@link DtypeMismatch}; an absent key alone gives no type to compare against.
     *
     * @throws IllegalArgumentException if a column that declared a {@link Kind} has, as its
     *     first non-{@code null} value, something that isn't a {@code String}, an integral or
     *     floating-point {@link Number}, or a {@link Boolean} — see {@link Kind}
     */
    public ValidationReport validate(List<Map<String, Object>> rows) {
        List<String> missingColumns = new ArrayList<>();
        List<DtypeMismatch> dtypeMismatches = new ArrayList<>();
        List<CheckFailure> checkFailures = new ArrayList<>();

        for (ColumnSchema column : columns) {
            String name = column.name();
            List<Object> values = new ArrayList<>(rows.size());
            boolean present = false;
            Object firstNonNull = null;
            boolean foundNonNull = false;

            for (Map<String, Object> row : rows) {
                if (row.containsKey(name)) {
                    present = true;
                    Object value = row.get(name);
                    values.add(value);
                    if (!foundNonNull && value != null) {
                        firstNonNull = value;
                        foundNonNull = true;
                    }
                } else {
                    values.add(null);
                }
            }

            if (!present) {
                missingColumns.add(name);
                continue;
            }

            if (column.declaredKind() != null && foundNonNull) {
                Kind actual = Kind.of(firstNonNull);
                if (actual != column.declaredKind()) {
                    dtypeMismatches.add(new DtypeMismatch(name, column.declaredKind(), actual));
                    continue;
                }
            }

            for (NamedCheck check : column.checks()) {
                boolean[] passed = check.evaluate().apply(values);
                int failingRows = 0;
                for (boolean p : passed) {
                    if (!p) {
                        failingRows++;
                    }
                }
                if (failingRows > 0) {
                    checkFailures.add(new CheckFailure(name, check.name(), failingRows));
                }
            }
        }

        boolean passed = missingColumns.isEmpty() && dtypeMismatches.isEmpty() && checkFailures.isEmpty();
        return new ValidationReport(
                passed, List.copyOf(missingColumns), List.copyOf(dtypeMismatches), List.copyOf(checkFailures));
    }
}
