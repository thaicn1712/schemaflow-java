package io.github.thaicn1712.schemaflow;

/** One declared check that at least one row failed, and how many rows failed it. */
public record CheckFailure(String column, String check, int failingRows) {}
