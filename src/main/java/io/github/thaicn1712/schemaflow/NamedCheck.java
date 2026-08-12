package io.github.thaicn1712.schemaflow;

import java.util.List;
import java.util.function.Function;

/**
 * One column check: a name (reported on {@link CheckFailure}) plus a function from the
 * column's values, one per row in row order, to a pass/fail flag per row. A {@link Function}
 * rather than a plain {@code Predicate<Object>} because {@link ColumnSchema#unique()} needs to
 * see every row's value at once (a duplicate can only be judged against the values before it).
 *
 * <p>Package-private: this is {@link TableSchema}'s view of what {@link ColumnSchema} built,
 * not part of the public API.
 */
record NamedCheck(String name, Function<List<Object>, boolean[]> evaluate) {}
