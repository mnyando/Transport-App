package com.example.transportapp;

import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;

/**
 * A new student's ID number is also the Firestore document ID of their record
 * ({@code students/{grade}/studentList/{studentId}}, see {@link StudentRecords}), so it must be a
 * valid document ID. A "/" splits the path: one slash crashed Add Student, and two saved the child
 * where no screen (and no security rule) could find them.
 */
final class StudentIds {

    /** Firestore's limit for a document ID. */
    private static final int MAX_BYTES = 1500;

    private StudentIds() {}

    static boolean isValid(@Nullable String id) {
        if (id == null) return false;
        String trimmed = id.trim();
        if (trimmed.isEmpty() || trimmed.contains("/")) return false;
        if (trimmed.equals(".") || trimmed.equals("..")) return false;
        // IDs like __name__ are reserved by Firestore.
        if (trimmed.length() >= 4 && trimmed.startsWith("__") && trimmed.endsWith("__")) return false;
        return trimmed.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
