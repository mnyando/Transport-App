package com.example.transportapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The school's alert list: SOS first, then children who may still be on the bus. */
public class SchoolAlertTest {

    private static SchoolAlert alert(String id, String type, String status, long timestamp) {
        return new SchoolAlert(id, type, status, "Amy", "Grade 1", "BUS 1", "Dan", "msg", timestamp);
    }

    private static List<String> ids(List<SchoolAlert> alerts) {
        List<String> ids = new ArrayList<>();
        for (SchoolAlert a : alerts) ids.add(a.id);
        return ids;
    }

    @Test
    public void sosComesFirstThenUrgentThenTheRestNewestFirst() {
        List<SchoolAlert> sorted = SchoolAlert.sortedForDisplay(Arrays.asList(
                alert("pickupOld", "pickup", "unmarked", 1),
                alert("dropoff", "dropoff", "not_done", 2),
                alert("pickupNew", "pickup", "not_done", 5),
                alert("sosOld", "sos", "emergency", 3),
                alert("eod", "end_of_day", "not_dropped", 4),
                alert("sosNew", "sos", "emergency", 6)));
        assertEquals(Arrays.asList("sosNew", "sosOld", "eod", "dropoff", "pickupNew", "pickupOld"), ids(sorted));
    }

    @Test
    public void urgencyFollowsTheRiskToTheChild() {
        assertTrue(alert("a", "sos", null, 0).isUrgent());
        assertTrue("may still be on the bus", alert("b", "dropoff", "unmarked", 0).isUrgent());
        assertTrue(alert("c", "end_of_day", null, 0).isUrgent());
        assertFalse(alert("d", "pickup", "not_done", 0).isUrgent());
    }

    @Test
    public void titlesMatchTheTypeAndStatus() {
        assertEquals(R.string.school_alert_title_sos, alert("a", "sos", "emergency", 0).titleRes());
        assertEquals(R.string.school_alert_title_not_picked, alert("b", "pickup", "not_done", 0).titleRes());
        assertEquals(R.string.school_alert_title_pickup_unconfirmed, alert("c", "pickup", "unmarked", 0).titleRes());
        assertEquals(R.string.school_alert_title_not_dropped, alert("d", "dropoff", "not_done", 0).titleRes());
        assertEquals(R.string.school_alert_title_dropoff_unconfirmed, alert("e", "dropoff", "unmarked", 0).titleRes());
        assertEquals(R.string.school_alert_title_end_of_day, alert("f", "end_of_day", null, 0).titleRes());
        assertEquals(R.string.school_alert_title_other, alert("g", null, null, 0).titleRes());
    }

    @Test
    public void newestSosIsNamedOnTheBanner() {
        assertNull(SchoolAlert.newestSos(Collections.singletonList(alert("p", "pickup", "unmarked", 9))));
        assertEquals("sos2", SchoolAlert.newestSos(Arrays.asList(
                alert("sos1", "sos", null, 1), alert("p", "pickup", null, 9), alert("sos2", "sos", null, 5))).id);
    }
}
