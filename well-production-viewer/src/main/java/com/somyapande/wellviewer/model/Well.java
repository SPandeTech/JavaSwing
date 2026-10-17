package com.somyapande.wellviewer.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Domain model for an oil &amp; gas well (identity + metadata only).
 * Production volumes live in {@link ProductionRecord}.
 */
public final class Well {

    private final String id;
    private final String name;
    private final String field;
    private final String location;
    private final WellStatus status;
    private final LocalDate completionDate;

    public Well(
            String id,
            String name,
            String field,
            String location,
            WellStatus status,
            LocalDate completionDate) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.field = Objects.requireNonNull(field, "field");
        this.location = Objects.requireNonNull(location, "location");
        this.status = Objects.requireNonNull(status, "status");
        this.completionDate = Objects.requireNonNull(completionDate, "completionDate");
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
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
        return "Well{id='" + id + "', name='" + name + "', status=" + status + '}';
    }
}
