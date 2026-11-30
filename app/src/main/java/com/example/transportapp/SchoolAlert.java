package com.example.transportapp;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * One open alert for the school, from {@code schoolAlerts/{id}}:
 * <ul>
 *   <li>{@code sos}: the driver pressed SOS (TripAlerts.sendSos);</li>
 *   <li>{@code pickup} / {@code dropoff}: a child the driver marked as not picked up / not dropped
 *       off ({@code not_done}) or left unmarked ({@code unmarked}) when completing a trip;</li>
 *   <li>{@code end_of_day}: a child picked up today but never dropped off (endOfDayCheck).</li>
 * </ul>
 * The school marks an alert handled ({@code resolved}) on {@link SchoolAlertsActivity}.
 */
final class SchoolAlert {

    static final String TYPE_SOS = "sos";
    static final String TYPE_PICKUP = "pickup";
    static final String TYPE_DROPOFF = "dropoff";
    static final String TYPE_END_OF_DAY = "end_of_day";
    static final String STATUS_NOT_DONE = "not_done";

    final String id;
    @Nullable final String type;
    @Nullable final String status;
    @Nullable final String studentName;
    @Nullable final String grade;
    @Nullable final String vehicle;
    @Nullable final String driverName;
    @Nullable final String message;
    final long timestamp;

    SchoolAlert(String id, @Nullable String type, @Nullable String status, @Nullable String studentName,
                @Nullable String grade, @Nullable String vehicle, @Nullable String driverName,
                @Nullable String message, long timestamp) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.studentName = studentName;
        this.grade = grade;
        this.vehicle = vehicle;
        this.driverName = driverName;
        this.message = message;
        this.timestamp = timestamp;
    }

    static SchoolAlert from(DocumentSnapshot doc) {
        Long ts = doc.getLong("timestamp");
        return new SchoolAlert(doc.getId(), doc.getString("type"), doc.getString("status"),
                doc.getString("studentName"), doc.getString("grade"), doc.getString("vehicle"),
                doc.getString("driverName"), doc.getString("message"), ts != null ? ts : 0L);
    }

    boolean isSos() {
        return TYPE_SOS.equals(type);
    }

    /** SOS calls and children who may still be on the bus. */
    boolean isUrgent() {
        return isSos() || TYPE_DROPOFF.equals(type) || TYPE_END_OF_DAY.equals(type);
    }

    /** Row title, formatted with the bus name. */
    @StringRes
    int titleRes() {
        boolean notDone = STATUS_NOT_DONE.equals(status);
        if (isSos()) return R.string.school_alert_title_sos;
        if (TYPE_PICKUP.equals(type)) {
            return notDone ? R.string.school_alert_title_not_picked : R.string.school_alert_title_pickup_unconfirmed;
        }
        if (TYPE_DROPOFF.equals(type)) {
            return notDone ? R.string.school_alert_title_not_dropped : R.string.school_alert_title_dropoff_unconfirmed;
        }
        if (TYPE_END_OF_DAY.equals(type)) return R.string.school_alert_title_end_of_day;
        return R.string.school_alert_title_other;
    }

    /** SOS first, then other urgent alerts, then the rest; newest first within each group. */
    static List<SchoolAlert> sortedForDisplay(List<SchoolAlert> alerts) {
        List<SchoolAlert> sorted = new ArrayList<>(alerts);
        sorted.sort((a, b) -> {
            int rank = Integer.compare(rank(a), rank(b));
            return rank != 0 ? rank : Long.compare(b.timestamp, a.timestamp);
        });
        return sorted;
    }

    private static int rank(@NonNull SchoolAlert a) {
        return a.isSos() ? 0 : a.isUrgent() ? 1 : 2;
    }

    /** The newest SOS in the list, or null. */
    @Nullable
    static SchoolAlert newestSos(List<SchoolAlert> alerts) {
        SchoolAlert newest = null;
        for (SchoolAlert a : alerts) {
            if (a.isSos() && (newest == null || a.timestamp > newest.timestamp)) newest = a;
        }
        return newest;
    }
}
