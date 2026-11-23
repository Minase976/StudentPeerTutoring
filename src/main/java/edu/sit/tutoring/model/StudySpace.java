package edu.sit.tutoring.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import edu.sit.tutoring.model.enums.SpaceType;

/**
 * A bookable room or huddle space (FR-12, FR-13).
 *
 * <p>{@code active} is a soft delete: an administrator retires a space that already has
 * reservations instead of deleting the row, so old bookings keep pointing at a real name.
 */
public final class StudySpace {

    private final String id;
    private final String name;
    private final String location;
    private final int capacity;
    private final SpaceType type;
    private final List<AvailabilitySlot> slots = new ArrayList<>();

    private boolean active;

    public StudySpace(String id,
                      String name,
                      String location,
                      int capacity,
                      SpaceType type,
                      boolean active,
                      List<AvailabilitySlot> slots) {
        this.id = ModelChecks.requireText(id, "id");
        this.name = ModelChecks.requireText(name, "name");
        this.location = ModelChecks.requireText(location, "location");
        // A capacity of 1 cannot host a study pair, so the D9 admin rule will reject it;
        // the model only refuses values that make no physical sense at all.
        this.capacity = ModelChecks.requirePositive(capacity, "capacity");
        this.type = Objects.requireNonNull(type, "type");
        this.active = active;
        if (slots != null) {
            for (AvailabilitySlot slot : slots) {
                this.slots.add(Objects.requireNonNull(slot, "slots entry"));
            }
        }
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }

    public int getCapacity() {
        return capacity;
    }

    public SpaceType getType() {
        return type;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<AvailabilitySlot> getSlots() {
        return Collections.unmodifiableList(slots);
    }

    public void addSlot(AvailabilitySlot slot) {
        slots.add(Objects.requireNonNull(slot, "slot"));
    }

    public void removeSlot(AvailabilitySlot slot) {
        slots.remove(slot);
    }

    /**
     * True when at least one of this space's weekly windows covers the requested date and
     * time. This answers "is the space open then?" only — it says nothing about whether
     * somebody already booked it, which is the reservation service's job on Day 14.
     */
    public boolean hasSlotCovering(LocalDate date, LocalTime start, LocalTime end) {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");

        for (AvailabilitySlot slot : slots) {
            if (slot.isOn(date) && slot.covers(start, end)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return id + " " + name + " (" + location + ", " + capacity + " seats, " + type + ")";
    }
}
