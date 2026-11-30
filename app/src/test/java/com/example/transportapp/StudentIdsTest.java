package com.example.transportapp;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Student IDs become Firestore document IDs, so path characters must be refused. */
public class StudentIdsTest {

    @Test
    public void ordinaryIdsAreAccepted() {
        assertTrue(StudentIds.isValid("2024-015"));
        assertTrue(StudentIds.isValid("ADM 1234"));
        assertTrue(StudentIds.isValid(" 42 "));
        assertTrue(StudentIds.isValid("a.b"));
    }

    @Test
    public void slashesAreRefused() {
        assertFalse(StudentIds.isValid("2024/015"));
        assertFalse(StudentIds.isValid("ADM/2024/015"));
        assertFalse(StudentIds.isValid("/"));
    }

    @Test
    public void emptyDotsAndReservedIdsAreRefused() {
        assertFalse(StudentIds.isValid(null));
        assertFalse(StudentIds.isValid("   "));
        assertFalse(StudentIds.isValid("."));
        assertFalse(StudentIds.isValid(".."));
        assertFalse(StudentIds.isValid("__id__"));
        assertTrue("two underscores alone are fine", StudentIds.isValid("__"));
    }

    @Test
    public void overlongIdsAreRefused() {
        StringBuilder id = new StringBuilder();
        for (int i = 0; i < 1501; i++) id.append('x');
        assertFalse(StudentIds.isValid(id.toString()));
    }
}
