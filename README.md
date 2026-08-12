# schemaflow-java

[![CI](https://github.com/thaicn1712/schemaflow-java/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/thaicn1712/schemaflow-java/actions/workflows/ci.yml)
[![license](https://img.shields.io/github/license/thaicn1712/schemaflow-java.svg?style=flat)](LICENSE)

Pandera-style declarative schema validation for record tables, in Java. The Java port of
[`schemaflow`](https://crates.io/crates/schemaflow) (Rust) — same idea, adapted to Java.

## Why this port looks different from the Rust original

`schemaflow` validates a Polars `DataFrame`: a strongly-typed, columnar in-memory table. Java
has no equivalent in wide, dependency-free use — pulling in a columnar library just to validate
data would defeat the point of a small, standalone validator. What Java code actually has,
whether it came from a JSON payload, a CSV file, or a JDBC `ResultSet`, is a
**`List<Map<String, Object>>`**: a list of row-records, each one a `String`-keyed bag of column
values. So that's what this port validates, and every design decision below follows from that
one change of shape.

The consequence worth knowing before you use this: a Polars `DataFrame` column has one static
type shared by every row, so the Rust crate reads a column's dtype straight off the frame's
schema. A `List<Map<String, Object>>` has no such thing — each row is free to carry a different
shape — so `TableSchema.validate` **infers** a declared column's actual `Kind` from the first
row whose map contains that key with a non-`null` value. If a row's value doesn't match what
earlier rows implied, that's on you (or a `.kind(...)` declaration to catch it, which still
compares only against the one inferred type, not every row). Full details, including how a
`null`-valued first occurrence is handled, are in the `TableSchema.validate` Javadoc.

## Install

Not published to Maven Central — pull it straight from GitHub via [JitPack](https://jitpack.io/#thaicn1712/schemaflow-java):

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.thaicn1712</groupId>
    <artifactId>schemaflow-java</artifactId>
    <version>main-SNAPSHOT</version> <!-- or a tagged release -->
</dependency>
```

## Usage

```java
import io.github.thaicn1712.schemaflow.*;
import java.util.List;
import java.util.Map;

List<Map<String, Object>> rows = List.of(
    Map.of("id", 1L, "age", 25L, "email", "a@b.com", "status", "active"),
    Map.of("id", 2L, "age", 30L, "email", "b@c.com", "status", "pending")
);

TableSchema schema = TableSchema.create()
    .column(ColumnSchema.of("id").notNull().unique())
    .column(ColumnSchema.of("age").ge(0).le(120))
    .column(ColumnSchema.of("email").matchesRegex("^\\S+@\\S+\\.\\S+$"))
    .column(ColumnSchema.of("status").isIn(List.of("active", "pending")));

ValidationReport report = schema.validate(rows);
if (!report.passed()) {
    for (CheckFailure f : report.checkFailures()) {
        System.out.println(f.column() + "." + f.check() + ": " + f.failingRows() + " rows failed");
    }
    for (String missing : report.missingColumns()) {
        System.out.println("missing column: " + missing);
    }
}
```

Nothing here throws for a validation failure — a missing column, a dtype mismatch, and every
failing check all land on the `ValidationReport`, never as an exception. `TableSchema.validate`
runs the row loop itself (there's no lazy query planner to hand it to, unlike Polars), so it's a
straightforward O(columns × rows) scan, not O(columns) filtered queries.

## Built-in checks

`notNull`, `unique` (flags every row after a value's first occurrence), `ge`/`le`/`gt`/`lt`,
`matchesRegex`, `isIn`, plus `kind(Kind.STRING | LONG | DOUBLE | BOOLEAN)` for a one-time
column-type check. `.custom(name, predicate)` accepts any `Predicate<Object>` for anything the
built-ins don't cover — it's handed the raw (possibly `null`) row value and should return `true`
for a passing row.

A missing column or a dtype mismatch skips that column's *rule* checks — not the whole
validation, every other declared column still gets checked — and reports the reason instead of
guessing at values it can't meaningfully compare.

## Examples

```bash
mvn -q compile exec:java -Dexec.mainClass=io.github.thaicn1712.schemaflow.examples.CustomerOrdersExample
```

An orders table missing a column the pipeline downstream expects, with a dtype mismatch, and a
few rows that break business rules — same scenario as the Rust crate's `customer_orders`
example.

## License

MIT
