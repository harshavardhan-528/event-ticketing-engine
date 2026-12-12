import http from "k6/http";
import { check, sleep } from "k6";
import { uuidv4 } from "https://jslib.k6.io/k6-utils/1.4.0/index.js";

export const options = {
  stages: [
    { duration: "10s", target: 100 },
    { duration: "30s", target: 500 },
    { duration: "10s", target: 0 },
  ],
};

const BASE_URL = "http://localhost:8080/api";

export default function () {
  const eventsRes = http.get(`${BASE_URL}/events`);
  const events = eventsRes.json();
  if (!events || events.length === 0) return;

  const eventId = events[0].id;
  const seatsRes = http.get(`${BASE_URL}/events/${eventId}/seats`);
  const available = seatsRes.json().filter((s) => s.status === "AVAILABLE");
  if (available.length === 0) return;

  const targetSeat = available[Math.floor(Math.random() * available.length)];
  const userId = `k6-user-${__VU}-${__ITER}`;

  const lockRes = http.post(
    `${BASE_URL}/events/${eventId}/seats/${targetSeat.id}/lock`,
    JSON.stringify({ userId }),
    { headers: { "Content-Type": "application/json" } }
  );

  check(lockRes, {
    "lock handled cleanly (200 or 409)": (r) => r.status === 200 || r.status === 409,
  });

  if (lockRes.status === 200) {
    sleep(0.2);
    const confirmRes = http.post(
      `${BASE_URL}/bookings/confirm`,
      JSON.stringify({ eventId, seatId: targetSeat.id, userId }),
      {
        headers: {
          "Content-Type": "application/json",
          "Idempotency-Key": uuidv4(),
        },
      }
    );
    check(confirmRes, {
      "confirm handled cleanly (200 or 409)": (r) => r.status === 200 || r.status === 409,
    });
  }
}
