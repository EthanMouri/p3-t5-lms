/** Checks readable deadlines, including real month lengths, leap years, and expiry. */
import { describe, expect, it } from "vitest";
import { formatTimeRemaining } from "./formatTimeRemaining";
import { availability, scoreBand } from "./assessment";

describe("assessment time remaining", () => {
  const now = Date.parse("2026-12-06T12:00:00Z");
  it("omits leading empty units but keeps the smaller units", () => {
    expect(formatTimeRemaining("2026-12-06T14:01:02Z", now)).toBe(
      "2 hours, 1 minute, 2 seconds remaining",
    );
    expect(formatTimeRemaining("2026-12-06T14:00:00Z", now)).toBe(
      "2 hours, 0 minutes, 0 seconds remaining",
    );
    expect(formatTimeRemaining("2026-12-06T12:01:01Z", now)).toBe(
      "1 minute, 1 second remaining",
    );
  });
  it("uses calendar years and months instead of assuming every month is 30 days", () => {
    expect(
      formatTimeRemaining(
        "2028-02-29T12:00:00Z",
        Date.parse("2027-01-31T12:00:00Z"),
      ),
    ).toBe("1 year, 1 month, 0 days, 0 hours, 0 minutes, 0 seconds remaining");
    expect(
      formatTimeRemaining(
        "2026-02-28T12:00:00Z",
        Date.parse("2026-01-31T12:00:00Z"),
      ),
    ).toBe("1 month, 0 days, 0 hours, 0 minutes, 0 seconds remaining");
  });
  it("rounds a partial last second up and never shows negative time", () => {
    expect(formatTimeRemaining("2026-12-06T12:00:00.100Z", now)).toBe(
      "1 second remaining",
    );
    expect(formatTimeRemaining("2026-12-06T11:00:00Z", now)).toBe(
      "0 seconds remaining",
    );
    expect(formatTimeRemaining("invalid", now)).toBe("0 seconds remaining");
  });
  it("closes exactly at the deadline and opens exactly at the start", () => {
    const a = {
      startAt: "2026-12-06T12:00:00Z",
      dueAt: "2026-12-06T13:00:00Z",
    };
    expect(availability(a, now - 1)).toBe("future");
    expect(availability(a, now)).toBe("open");
    expect(availability(a, now + 3600000)).toBe("closed");
  });
  it("uses the real score at each color boundary", () => {
    expect(
      [64, 65, 79, 80, 89, 90].map((earnedPoints) =>
        scoreBand({ earnedPoints, totalPoints: 100 }),
      ),
    ).toEqual([
      "red",
      "yellow",
      "yellow",
      "light-green",
      "light-green",
      "dark-green",
    ]);
  });
});
