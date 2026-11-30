// Unit tests for the pure helpers in index.js (review #18). Run: cd functions && npm test
const test = require("node:test");
const assert = require("node:assert");
const { startOfTodayIn, missingDropOff, busDocId, isSchoolRole, schoolAlertPush } = require("../index.js")._test;

test("midnight in Johannesburg (UTC+2)", () => {
  const now = new Date("2026-11-13T15:30:00Z"); // 17:30 local
  assert.strictEqual(new Date(startOfTodayIn("Africa/Johannesburg", now)).toISOString(), "2026-11-12T22:00:00.000Z");
});

test("midnight just after the local date changes", () => {
  const now = new Date("2026-11-13T22:30:00Z"); // 00:30 on the 14th in Johannesburg
  assert.strictEqual(new Date(startOfTodayIn("Africa/Johannesburg", now)).toISOString(), "2026-11-13T22:00:00.000Z");
});

test("midnight in a zone west of UTC", () => {
  const now = new Date("2026-11-13T03:00:00Z"); // 22:00 on the 12th in New York (UTC-5)
  assert.strictEqual(new Date(startOfTodayIn("America/New_York", now)).toISOString(), "2026-11-12T05:00:00.000Z");
});

const since = 1_000;

test("picked up and dropped off is fine", () => {
  assert.strictEqual(missingDropOff({
    pickupStatus: { isPicked: true, timestamp: 2_000 },
    dropoffStatus: { isDropped: true, timestamp: 3_000 },
  }, since), false);
});

test("picked up with no drop-off is missing", () => {
  assert.strictEqual(missingDropOff({ pickupStatus: { isPicked: true, timestamp: 2_000 } }, since), true);
});

test("marked not dropped is missing", () => {
  assert.strictEqual(missingDropOff({
    pickupStatus: { isPicked: true, timestamp: 2_000 },
    dropoffStatus: { isDropped: false, timestamp: 3_000 },
  }, since), true);
});

test("yesterday's drop-off does not count for today's pick-up", () => {
  assert.strictEqual(missingDropOff({
    pickupStatus: { isPicked: true, timestamp: 2_000 },
    dropoffStatus: { isDropped: true, timestamp: 500 },
  }, since), true);
});

test("not picked up, or picked up before today, is not reported", () => {
  assert.strictEqual(missingDropOff({ pickupStatus: { isPicked: false, timestamp: 2_000 } }, since), false);
  assert.strictEqual(missingDropOff({ pickupStatus: { isPicked: true, timestamp: 500 } }, since), false);
  assert.strictEqual(missingDropOff({}, since), false);
});

test("bus document IDs match the app", () => {
  assert.strictEqual(busDocId(" KBX 1/2 "), "KBX 1_2");
  assert.strictEqual(busDocId(null), "");
});

test("school accounts are recognised whatever the case", () => {
  assert.strictEqual(isSchoolRole("school"), true);
  assert.strictEqual(isSchoolRole(" School "), true);
  assert.strictEqual(isSchoolRole("parent"), false);
  assert.strictEqual(isSchoolRole("driver"), false);
  assert.strictEqual(isSchoolRole(undefined), false);
});

test("an SOS is pushed to the school as urgent and never collapsed", () => {
  const push = schoolAlertPush({ type: "sos", vehicle: "KBX 1", message: "SOS from Dan on bus KBX 1" });
  assert.strictEqual(push.title, "SOS on bus KBX 1");
  assert.strictEqual(push.body, "SOS from Dan on bus KBX 1");
  assert.strictEqual(push.tag, null);
  assert.strictEqual(push.urgent, true);
});

test("an unconfirmed drop-off is urgent and grouped by trip", () => {
  const push = schoolAlertPush({ type: "dropoff", status: "unmarked", studentName: "Amy", vehicle: "KBX 1", tripId: "T1" });
  assert.strictEqual(push.title, "Drop-off not confirmed on bus KBX 1");
  assert.match(push.body, /did not confirm that Amy was dropped off/);
  assert.strictEqual(push.tag, "trip_T1");
  assert.strictEqual(push.urgent, true);
});

test("a child marked not picked up is reported but not urgent", () => {
  const push = schoolAlertPush({ type: "pickup", status: "not_done", studentName: "Ben", tripId: "T2" });
  assert.match(push.body, /^Ben was marked as not picked up\./);
  assert.strictEqual(push.title, "Pick-up not confirmed on a bus");
  assert.strictEqual(push.urgent, false);
});

test("end-of-day alerts are not pushed again (the check sends its own summary)", () => {
  assert.strictEqual(schoolAlertPush({ type: "end_of_day" }), null);
  assert.strictEqual(schoolAlertPush(null), null);
});
