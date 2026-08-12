package io.github.thaicn1712.schemaflow;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * One column's expected shape and rules: an optional {@link Kind}, checked once against the
 * column as a whole, plus zero or more named checks run against every row's value for it.
 *
 * <p>Every builder method mutates the receiver and returns it, for chaining — the same
 * convention {@code Guard.with} uses in the sibling {@code guardflow-java}. Build one
 * {@code ColumnSchema} per {@link TableSchema#column}; don't share a single instance across
 * two schemas unless that sharing is intentional.
 */
public final class ColumnSchema {
    private final String name;
    private Kind kind;
    private final List<NamedCheck> checks = new ArrayList<>();

    private ColumnSchema(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public static ColumnSchema of(String name) {
        return new ColumnSchema(name);
    }

    String name() {
        return name;
    }

    Kind declaredKind() {
        return kind;
    }

    List<NamedCheck> checks() {
        return checks;
    }

    /** Requires this exact {@link Kind} (checked once for the column, not per row — see {@link TableSchema#validate}). */
    public ColumnSchema kind(Kind k) {
        this.kind = k;
        return this;
    }

    /** Fails a row whose value for this column is absent from the row or {@code null}. */
    public ColumnSchema notNull() {
        checks.add(new NamedCheck("not_null", perValue(Objects::nonNull)));
        return this;
    }

    /**
     * Fails every row after a value's first occurrence. Equality is {@link Objects#equals}, so
     * an absent key and an explicit {@code null} both count as the same "no value" and dedupe
     * against each other, and boxed numeric types compare by {@code equals} (a {@code Long} 3
     * and an {@code Integer} 3 are <em>not</em> equal) — declare a {@link #kind} if the column
     * should be numerically uniform.
     */
    public ColumnSchema unique() {
        checks.add(new NamedCheck("unique", ColumnSchema::firstOccurrenceOnly));
        return this;
    }

    /** Fails a row whose value isn't a {@link Number} {@code >= min}. */
    public ColumnSchema ge(double min) {
        checks.add(new NamedCheck("ge", perValue(v -> asDouble(v) != null && asDouble(v) >= min)));
        return this;
    }

    /** Fails a row whose value isn't a {@link Number} {@code <= max}. */
    public ColumnSchema le(double max) {
        checks.add(new NamedCheck("le", perValue(v -> asDouble(v) != null && asDouble(v) <= max)));
        return this;
    }

    /** Fails a row whose value isn't a {@link Number} strictly greater than {@code min}. */
    public ColumnSchema gt(double min) {
        checks.add(new NamedCheck("gt", perValue(v -> asDouble(v) != null && asDouble(v) > min)));
        return this;
    }

    /** Fails a row whose value isn't a {@link Number} strictly less than {@code max}. */
    public ColumnSchema lt(double max) {
        checks.add(new NamedCheck("lt", perValue(v -> asDouble(v) != null && asDouble(v) < max)));
        return this;
    }

    /**
     * Fails a row whose value, converted with {@link String#valueOf}, doesn't contain a match
     * for {@code pattern} anywhere in it (a {@link java.util.regex.Matcher#find} search, not a
     * full-string {@code matches} — write {@code ^...$} yourself if you need the whole value
     * anchored, same as the Rust original's {@code matches_regex}).
     */
    public ColumnSchema matchesRegex(String pattern) {
        Pattern compiled = Pattern.compile(pattern);
        checks.add(new NamedCheck(
                "matches_regex", perValue(v -> v != null && compiled.matcher(String.valueOf(v)).find())));
        return this;
    }

    /** Fails a row whose value, converted with {@link String#valueOf}, isn't one of {@code choices}. */
    public ColumnSchema isIn(List<String> choices) {
        List<String> copy = List.copyOf(choices);
        checks.add(new NamedCheck("is_in", perValue(v -> v != null && copy.contains(String.valueOf(v)))));
        return this;
    }

    /**
     * Any check not covered by the built-ins: {@code check} is applied directly to each row's
     * raw value (which may be {@code null}) and should return {@code true} for a passing row.
     */
    public ColumnSchema custom(String name, Predicate<Object> check) {
        checks.add(new NamedCheck(name, perValue(check)));
        return this;
    }

    private static Double asDouble(Object value) {
        return (value instanceof Number n) ? n.doubleValue() : null;
    }

    private static boolean[] firstOccurrenceOnly(List<Object> values) {
        boolean[] passed = new boolean[values.size()];
        Set<Object> seen = new HashSet<>();
        for (int i = 0; i < values.size(); i++) {
            passed[i] = seen.add(values.get(i));
        }
        return passed;
    }

    private static Function<List<Object>, boolean[]> perValue(Predicate<Object> predicate) {
        return values -> {
            boolean[] passed = new boolean[values.size()];
            for (int i = 0; i < values.size(); i++) {
                passed[i] = predicate.test(values.get(i));
            }
            return passed;
        };
    }
}
