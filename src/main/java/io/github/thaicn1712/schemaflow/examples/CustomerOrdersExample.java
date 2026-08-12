package io.github.thaicn1712.schemaflow.examples;

import io.github.thaicn1712.schemaflow.CheckFailure;
import io.github.thaicn1712.schemaflow.ColumnSchema;
import io.github.thaicn1712.schemaflow.DtypeMismatch;
import io.github.thaicn1712.schemaflow.Kind;
import io.github.thaicn1712.schemaflow.TableSchema;
import io.github.thaicn1712.schemaflow.ValidationReport;
import java.util.List;
import java.util.Map;

/**
 * A typical "validate before you trust it" moment: an orders table — the kind of
 * {@code List<Map<String, Object>>} you get back from decoding a JSON payload — that's missing
 * a column the pipeline downstream expects, has a dtype mismatch, and a few rows that break
 * business rules.
 */
public final class CustomerOrdersExample {
    public static void main(String[] args) {
        List<Map<String, Object>> orders = List.of(
                Map.of(
                        "order_id", 1L,
                        "customer_email", "a@shop.com",
                        "quantity", "3", // should be numeric, arrived as a string
                        "status", "shipped"),
                Map.of(
                        "order_id", 2L,
                        "customer_email", "not-an-email",
                        "quantity", "5",
                        "status", "pending"),
                Map.of(
                        "order_id", 2L, // duplicate order_id
                        "customer_email", "c@shop.com",
                        "quantity", "-1",
                        "status", "shipped"),
                Map.of(
                        "order_id", 4L,
                        "customer_email", "d@shop.com",
                        "quantity", "2",
                        "status", "cancelled"));
        // note: no row carries a "warehouse_id" key at all — it never made it into the payload.

        TableSchema schema = TableSchema.create()
                .column(ColumnSchema.of("order_id").notNull().unique())
                .column(ColumnSchema.of("customer_email").matchesRegex("^\\S+@\\S+\\.\\S+$"))
                .column(ColumnSchema.of("quantity").kind(Kind.LONG).gt(0))
                .column(ColumnSchema.of("status").isIn(List.of("shipped", "pending", "cancelled")))
                // this pipeline also expects a warehouse_id column that never made it into the data
                .column(ColumnSchema.of("warehouse_id").notNull());

        ValidationReport report = schema.validate(orders);

        System.out.println("passed: " + report.passed());
        System.out.println();

        for (String missing : report.missingColumns()) {
            System.out.println("missing column: " + missing);
        }
        for (DtypeMismatch mismatch : report.dtypeMismatches()) {
            System.out.println(mismatch.column() + ": expected " + mismatch.expected() + ", got " + mismatch.actual());
        }
        for (CheckFailure failure : report.checkFailures()) {
            System.out.println(
                    failure.column() + "." + failure.check() + ": " + failure.failingRows() + " row(s) failed");
        }
    }
}
