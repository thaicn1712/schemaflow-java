package io.github.thaicn1712.schemaflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SchemaFlowTest {

    /** Builds a row map that, unlike {@link Map#of}, is allowed to hold {@code null} values. */
    private static Map<String, Object> row(Object... keyValuePairs) {
        Map<String, Object> row = new HashMap<>();
        for (int i = 0; i < keyValuePairs.length; i += 2) {
            row.put((String) keyValuePairs[i], keyValuePairs[i + 1]);
        }
        return row;
    }

    private static Optional<CheckFailure> find(ValidationReport report, String column, String check) {
        return report.checkFailures().stream()
                .filter(f -> f.column().equals(column) && f.check().equals(check))
                .findFirst();
    }

    @Test
    void aCleanTablePassesEveryRule() {
        List<Map<String, Object>> rows = List.of(
                row("id", 1L, "age", 25L, "email", "a@b.com", "status", "active"),
                row("id", 2L, "age", 30L, "email", "b@c.com", "status", "active"),
                row("id", 3L, "age", 40L, "email", "c@d.com", "status", "pending"));

        TableSchema schema = TableSchema.create()
                .column(ColumnSchema.of("id").notNull().unique())
                .column(ColumnSchema.of("age").ge(0).le(120))
                .column(ColumnSchema.of("email").matchesRegex("^\\S+@\\S+\\.\\S+$"))
                .column(ColumnSchema.of("status").isIn(List.of("active", "pending")));

        ValidationReport report = schema.validate(rows);
        assertTrue(report.passed());
        assertTrue(report.checkFailures().isEmpty());
    }

    @Test
    void reportsWhichColumnAndCheckFailedAndHowManyRows() {
        List<Map<String, Object>> rows = List.of(
                row("id", 1L, "age", 25L, "email", "a@b.com", "status", "active"),
                row("id", 2L, "age", -1L, "email", "not-an-email", "status", "pending"),
                row("id", 2L, "age", 150L, "email", "c@d.com", "status", "active"), // duplicate id
                row("id", 3L, "age", 40L, "email", "e@f.com", "status", "banned")); // invalid status

        TableSchema schema = TableSchema.create()
                .column(ColumnSchema.of("id").unique())
                .column(ColumnSchema.of("age").ge(0).le(120))
                .column(ColumnSchema.of("email").matchesRegex("^\\S+@\\S+\\.\\S+$"))
                .column(ColumnSchema.of("status").isIn(List.of("active", "pending")));

        ValidationReport report = schema.validate(rows);
        assertFalse(report.passed());

        assertEquals(1, find(report, "id", "unique").orElseThrow().failingRows());
        assertEquals(1, find(report, "age", "ge").orElseThrow().failingRows()); // -1: too low
        assertEquals(1, find(report, "age", "le").orElseThrow().failingRows()); // 150: too high
        assertEquals(1, find(report, "email", "matches_regex").orElseThrow().failingRows());
        assertEquals(1, find(report, "status", "is_in").orElseThrow().failingRows());
    }

    @Test
    void missingColumnIsReportedWithoutRunningItsChecks() {
        List<Map<String, Object>> rows = List.of(row("id", 1L), row("id", 2L), row("id", 3L));
        TableSchema schema = TableSchema.create().column(ColumnSchema.of("age").ge(0));

        ValidationReport report = schema.validate(rows);
        assertFalse(report.passed());
        assertEquals(List.of("age"), report.missingColumns());
        assertTrue(report.checkFailures().isEmpty());
    }

    @Test
    void dtypeMismatchIsReported() {
        List<Map<String, Object>> rows = List.of(row("age", "twenty-five"));
        TableSchema schema = TableSchema.create().column(ColumnSchema.of("age").kind(Kind.LONG));

        ValidationReport report = schema.validate(rows);
        assertFalse(report.passed());
        assertEquals(1, report.dtypeMismatches().size());
        assertEquals(Kind.LONG, report.dtypeMismatches().get(0).expected());
        assertEquals(Kind.STRING, report.dtypeMismatches().get(0).actual());
    }

    @Test
    void aDtypeMismatchSkipsThatColumnsChecksInsteadOfErroring() {
        List<Map<String, Object>> rows = List.of(row("quantity", "3"), row("quantity", "5"), row("quantity", "-1"));
        TableSchema schema =
                TableSchema.create().column(ColumnSchema.of("quantity").kind(Kind.LONG).gt(0));

        ValidationReport report = schema.validate(rows);
        assertFalse(report.passed());
        assertEquals(1, report.dtypeMismatches().size());
        assertTrue(report.checkFailures().isEmpty());
    }

    @Test
    void notNullFlagsRowsWhereTheKeyIsMissingOrTheValueIsNull() {
        List<Map<String, Object>> rows = List.of(
                row("name", "a"),
                row("name", (Object) null), // key present, value null
                row("other", "unrelated"), // key entirely absent from this row
                row("name", "c"));
        TableSchema schema = TableSchema.create().column(ColumnSchema.of("name").notNull());

        ValidationReport report = schema.validate(rows);
        assertFalse(report.passed());
        assertEquals(2, report.checkFailures().get(0).failingRows());
    }

    @Test
    void customCheckAcceptsAnArbitraryPredicate() {
        List<Map<String, Object>> rows = List.of(row("score", 10L), row("score", 20L), row("score", 30L));
        TableSchema schema = TableSchema.create()
                .column(ColumnSchema.of("score")
                        .custom("tens_or_thirties", value -> value.equals(10L) || value.equals(30L)));

        ValidationReport report = schema.validate(rows);
        assertFalse(report.passed());
        assertEquals(1, report.checkFailures().get(0).failingRows());
    }
}
