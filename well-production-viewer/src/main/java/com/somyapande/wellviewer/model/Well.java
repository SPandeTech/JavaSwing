package com.somyapande.wellviewer.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Domain model for an oil &amp; gas well (identity + metadata only).
 * Production volumes live in {@link ProductionRecord}.
 * <p>
 * {@code operator} is an empty string when the source has no operator
 * (the bundled {@code wells.csv} has no such column). {@code completionDate}
 * may be null: Colorado ECMC yearly production files do not include one.
 */
public final class Well {

    private final String id;
    private final String name;
    private final String operator;
    private final String field;
    private final String location;
    private final WellStatus status;
    private final LocalDate completionDate;

    /**
     * Constructor used by the bundled {@code wells.csv} loader and existing tests.
     * Operator is stored as an empty string. {@code completionDate} may be null.
     */
    public Well(
            String id,
            String name,
            String field,
            String location,
            WellStatus status,
            LocalDate completionDate) {
        this(id, name, "", field, location, status, completionDate);
    }

    /**
     * @param operator        operating company; {@code null} is stored as {@code ""}
     * @param completionDate  completion date, or {@code null} when the source has none
     */
    public Well(
            String id,
            String name,
            String operator,
            String field,
            String location,
            WellStatus status,
            LocalDate completionDate) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.operator = operator == null ? "" : operator;
        this.field = Objects.requireNonNull(field, "field");
        this.location = Objects.requireNonNull(location, "location");
        this.status = Objects.requireNonNull(status, "status");
        this.completionDate = completionDate;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /**
     * @return operating company, or an empty string when the source has none. Never null.
     */
    public String getOperator() {
        return operator;
    }

    public String getField() {
        return field;
    }

    public String getLocation() {
        return location;
    }

    public WellStatus getStatus() {
        return status;
    }

    /**
     * @return completion date, or {@code null} when the source does not include one
     */
    public LocalDate getCompletionDate() {
        return completionDate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Well well)) {
            return false;
        }
        return id.equals(well.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Well{id='" + id + "', name='" + name + "', operator='" + operator + "', status=" + status + '}';
    }
}
