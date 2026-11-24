package edu.sit.tutoring.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import edu.sit.tutoring.model.AvailabilitySlot;
import edu.sit.tutoring.model.PeerMentor;
import org.junit.jupiter.api.Test;

/**
 * The overlap policy (FR-09): overlapping refused, adjacent accepted.
 *
 * <p>The interesting cases are the boundaries, because that is where the rule is usually
 * written wrongly: 09:00–10:00 followed by 10:00–11:00 must pass, and 09:00–10:00 followed
 * by 09:59–11:00 must not.
 */
class MentorServiceTest {

    private static final String MENTOR_ID = "USR-0002";

    private final MentorService service = new MentorService();

    private static PeerMentor mentor() {
        return new PeerMentor(MENTOR_ID, "Amina Yusuf", "amina", "amina@student.sit.edu",
                "salt", "hash", true, LocalDate.of(2026, 11, 26),
                List.of("PROG1"), List.of());
    }

    private static AvailabilitySlot slot(String id, DayOfWeek day, String start, String end) {
        return MentorService.newSlot(id, MENTOR_ID, day, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void addsTheFirstSlot() {
        PeerMentor mentor = mentor();

        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.MONDAY, "09:00", "10:00"));

        assertEquals(1, service.listSlots(mentor).size());
        assertEquals(service.listSlots(mentor), mentor.getAvailability());
    }

    @Test
    void rejectsAnOverlappingSlot() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.MONDAY, "09:00", "10:00"));

        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> service.addSlot(mentor, slot("SLT-0002", DayOfWeek.MONDAY, "09:30", "10:30")));

        assertTrue(refusal.getMessage().contains("overlaps"), refusal.getMessage());
        assertTrue(refusal.getMessage().contains("Monday 09:00–10:00"), refusal.getMessage());
        // The refusal must not have half-applied the slot.
        assertEquals(1, service.listSlots(mentor).size());
    }

    @Test
    void rejectsASlotOneMinuteInside() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.MONDAY, "09:00", "10:00"));

        assertThrows(IllegalArgumentException.class,
                () -> service.addSlot(mentor, slot("SLT-0002", DayOfWeek.MONDAY, "09:59", "10:01")));
    }

    @Test
    void rejectsAnIdenticalSlot() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.WEDNESDAY, "14:00", "15:00"));

        // Same numbers, different id: a duplication, not a rearrangement of one row.
        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> service.addSlot(mentor, slot("SLT-0002", DayOfWeek.WEDNESDAY, "14:00", "15:00")));

        assertTrue(refusal.getMessage().contains("already"), refusal.getMessage());
    }

    @Test
    void acceptsAnAdjacentSlotAfter() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.MONDAY, "09:00", "10:00"));

        service.addSlot(mentor, slot("SLT-0002", DayOfWeek.MONDAY, "10:00", "11:00"));

        assertEquals(2, service.listSlots(mentor).size());
    }

    @Test
    void acceptsAnAdjacentSlotBefore() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.MONDAY, "10:00", "11:00"));

        service.addSlot(mentor, slot("SLT-0002", DayOfWeek.MONDAY, "09:00", "10:00"));

        assertEquals(2, service.listSlots(mentor).size());
    }

    @Test
    void acceptsTheSameTimesOnAnotherDay() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.MONDAY, "09:00", "10:00"));

        service.addSlot(mentor, slot("SLT-0002", DayOfWeek.TUESDAY, "09:00", "10:00"));

        assertEquals(2, service.listSlots(mentor).size());
    }

    @Test
    void rejectsASlotOwnedBySomebodyElse() {
        PeerMentor mentor = mentor();
        AvailabilitySlot spaceSlot = new AvailabilitySlot("SLT-0001", AvailabilitySlot.OWNER_SPACE,
                "SPC-0001", DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0));

        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> service.addSlot(mentor, spaceSlot));

        assertTrue(refusal.getMessage().contains("another owner"), refusal.getMessage());
        assertEquals(0, mentor.getAvailability().size());
    }

    @Test
    void removesASlot() {
        PeerMentor mentor = mentor();
        AvailabilitySlot first = slot("SLT-0001", DayOfWeek.MONDAY, "09:00", "10:00");
        service.addSlot(mentor, first);

        assertTrue(service.removeSlot(mentor, first));
        assertFalse(service.removeSlot(mentor, first));
        assertEquals(0, mentor.getAvailability().size());
    }

    @Test
    void listsSlotsMondayFirstWhateverTheInsertionOrder() {
        PeerMentor mentor = mentor();
        service.addSlot(mentor, slot("SLT-0001", DayOfWeek.FRIDAY, "09:00", "10:00"));
        service.addSlot(mentor, slot("SLT-0002", DayOfWeek.MONDAY, "14:00", "15:00"));
        service.addSlot(mentor, slot("SLT-0003", DayOfWeek.MONDAY, "09:00", "10:00"));

        assertEquals(List.of(DayOfWeek.MONDAY, DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                service.listSlots(mentor).stream().map(AvailabilitySlot::getDay).toList());
        assertEquals(LocalTime.of(9, 0), service.listSlots(mentor).get(0).getStart());
    }
}
