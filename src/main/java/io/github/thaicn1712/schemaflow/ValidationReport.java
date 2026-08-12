package io.github.thaicn1712.schemaflow;

import java.util.List;

/**
 * The result of {@link TableSchema#validate}. {@code passed} is exactly {@code
 * missingColumns.isEmpty() && dtypeMismatches.isEmpty() && checkFailures.isEmpty()}.
 */
public record ValidationReport(
        boolean passed,
        List<String> missingColumns,
        List<DtypeMismatch> dtypeMismatches,
        List<CheckFailure> checkFailures) {}
