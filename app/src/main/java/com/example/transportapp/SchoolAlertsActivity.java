package com.example.transportapp;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The school's open alerts: SOS calls and children a driver did not confirm (written by the
 * driver's phone, see {@link TripAlerts}), plus the end-of-day check. Drivers and parents are
 * told "the school has been alerted"; this is where the school sees it. The {@code notifySchoolAlert}
 * Cloud Function also pushes each new alert to school phones.
 *
 * The list is live while the screen is open. Tapping an alert shows the details and marks it
 * handled ({@code resolved}, which firestore.rules lets only the school change).
 */
public class SchoolAlertsActivity extends AppCompatActivity {

    /** Firestore allows at most 500 writes per batch. */
    private static final int BATCH_LIMIT = 450;

    private final List<SchoolAlert> alerts = new ArrayList<>();
    private FirebaseFirestore db;
    private AlertAdapter adapter;
    private TextView emptyText;
    private View progress;
    private MaterialButton markAllButton;
    private ListenerRegistration listener;

    /** Open (unresolved) alerts. Equality only, so Firestore's automatic index is enough. */
    static Query openAlerts(FirebaseFirestore db) {
        return db.collection(FirestorePaths.SCHOOL_ALERTS).whereEqualTo("resolved", false);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_school_alerts);
        db = FirebaseFirestore.getInstance();

        emptyText = findViewById(R.id.alertsEmptyText);
        progress = findViewById(R.id.alertsProgress);
        markAllButton = findViewById(R.id.markAllButton);
        markAllButton.setOnClickListener(v -> confirmMarkAll());

        RecyclerView list = findViewById(R.id.alertsRecyclerView);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AlertAdapter();
        list.setAdapter(adapter);
    }

    @Override
    protected void onStart() {
        super.onStart();
        listener = openAlerts(db).addSnapshotListener((snapshots, e) -> {
            progress.setVisibility(View.GONE);
            if (e != null) {
                UserErrors.show(this, getString(R.string.school_alerts_load_failed), e);
                return;
            }
            if (snapshots == null) return;
            List<SchoolAlert> loaded = new ArrayList<>();
            for (DocumentSnapshot doc : snapshots.getDocuments()) loaded.add(SchoolAlert.from(doc));
            alerts.clear();
            alerts.addAll(SchoolAlert.sortedForDisplay(loaded));
            adapter.notifyDataSetChanged();
            emptyText.setVisibility(alerts.isEmpty() ? View.VISIBLE : View.GONE);
            markAllButton.setVisibility(alerts.size() > 1 ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listener != null) listener.remove();
        listener = null;
    }

    private String busName(SchoolAlert alert) {
        return alert.vehicle != null && !alert.vehicle.isEmpty() ? alert.vehicle : getString(R.string.not_set);
    }

    private String title(SchoolAlert alert) {
        return getString(alert.titleRes(), busName(alert));
    }

    /** One line for the list: the child (or the SOS / end-of-day message) and the driver. */
    private String summary(SchoolAlert alert) {
        if (alert.isSos() || SchoolAlert.TYPE_END_OF_DAY.equals(alert.type)) {
            return alert.message != null ? alert.message : "";
        }
        List<String> parts = new ArrayList<>();
        if (alert.studentName != null) parts.add(alert.studentName);
        if (alert.grade != null) parts.add(alert.grade);
        if (alert.driverName != null) parts.add(getString(R.string.school_alert_driver, alert.driverName));
        return android.text.TextUtils.join(" · ", parts);
    }

    private void showDetails(SchoolAlert alert) {
        StringBuilder text = new StringBuilder();
        if (alert.isSos() || SchoolAlert.TYPE_END_OF_DAY.equals(alert.type)) {
            if (alert.message != null) text.append(alert.message).append("\n\n");
        }
        if (alert.studentName != null) {
            text.append(getString(R.string.school_alert_detail_child, alert.studentName,
                    alert.grade != null ? alert.grade : getString(R.string.not_set))).append('\n');
        }
        text.append(getString(R.string.school_alert_detail_bus, busName(alert))).append('\n');
        if (alert.driverName != null) {
            text.append(getString(R.string.school_alert_detail_driver, alert.driverName)).append('\n');
        }
        if (alert.timestamp > 0) {
            text.append(getString(R.string.school_alert_detail_time, DateUtils.formatDateTime(this,
                    alert.timestamp, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME)));
        }
        new AlertDialog.Builder(this)
                .setTitle(title(alert))
                .setMessage(text.toString().trim())
                .setPositiveButton(R.string.school_alert_mark_handled, (d, w) -> markHandled(listOf(alert)))
                .setNegativeButton(R.string.close, null)
                .show();
    }

    private static List<SchoolAlert> listOf(SchoolAlert alert) {
        List<SchoolAlert> one = new ArrayList<>();
        one.add(alert);
        return one;
    }

    private void confirmMarkAll() {
        if (alerts.isEmpty()) return;
        List<SchoolAlert> all = new ArrayList<>(alerts);
        new AlertDialog.Builder(this)
                .setTitle(R.string.school_alert_mark_all)
                .setMessage(getResources().getQuantityString(R.plurals.school_alert_mark_all_confirm,
                        all.size(), all.size()))
                .setPositiveButton(R.string.school_alert_mark_handled, (d, w) -> markHandled(all))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Sets resolved / resolvedAt / resolvedBy, the only fields the rules let the school change. */
    private void markHandled(List<SchoolAlert> toResolve) {
        Map<String, Object> update = new HashMap<>();
        update.put("resolved", true);
        update.put("resolvedAt", FieldValue.serverTimestamp());
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) update.put("resolvedBy", uid);

        List<Task<Void>> commits = new ArrayList<>();
        WriteBatch batch = db.batch();
        int writes = 0;
        for (SchoolAlert alert : toResolve) {
            DocumentReference ref = db.collection(FirestorePaths.SCHOOL_ALERTS).document(alert.id);
            batch.update(ref, update);
            if (++writes == BATCH_LIMIT) {
                commits.add(batch.commit());
                batch = db.batch();
                writes = 0;
            }
        }
        if (writes > 0) commits.add(batch.commit());
        markAllButton.setEnabled(false);
        Tasks.whenAll(commits).addOnCompleteListener(t -> {
            markAllButton.setEnabled(true);
            if (t.isSuccessful()) {
                Toast.makeText(this, R.string.school_alert_handled, Toast.LENGTH_SHORT).show();
            } else {
                UserErrors.show(this, getString(R.string.school_alert_update_failed), t.getException());
            }
        });
    }

    private class AlertAdapter extends RecyclerView.Adapter<AlertAdapter.Row> {

        @NonNull
        @Override
        public Row onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_school_alert, parent, false);
            Row row = new Row(view);
            view.setOnClickListener(v -> {
                int position = row.getBindingAdapterPosition();
                if (position != RecyclerView.NO_POSITION && position < alerts.size()) {
                    showDetails(alerts.get(position));
                }
            });
            return row;
        }

        @Override
        public void onBindViewHolder(@NonNull Row row, int position) {
            SchoolAlert alert = alerts.get(position);
            CharSequence when = alert.timestamp > 0
                    ? DateUtils.getRelativeTimeSpanString(alert.timestamp, System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS) : "";
            String title = title(alert);
            row.text1.setText(when.length() > 0 ? title + " · " + when : title);
            row.text2.setText(summary(alert));

            int container = alert.isSos() ? R.color.status_error_container
                    : alert.isUrgent() ? R.color.status_warning_container : R.color.tile_amber_container;
            int content = alert.isSos() ? R.color.status_on_error
                    : alert.isUrgent() ? R.color.status_on_warning : R.color.tile_on_amber;
            row.icon.setImageResource(alert.isUrgent() ? R.drawable.ic_warning_24 : R.drawable.ic_notification);
            row.icon.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(row.icon.getContext(), container)));
            row.icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(row.icon.getContext(), content)));
        }

        @Override
        public int getItemCount() {
            return alerts.size();
        }

        class Row extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView text1, text2;

            Row(@NonNull View itemView) {
                super(itemView);
                icon = itemView.findViewById(R.id.alertIcon);
                text1 = itemView.findViewById(android.R.id.text1);
                text2 = itemView.findViewById(android.R.id.text2);
            }
        }
    }
}
