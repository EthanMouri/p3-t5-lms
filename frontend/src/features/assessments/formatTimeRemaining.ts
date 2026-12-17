/** Formats an absolute deadline with real UTC calendar years/months, then smaller units. */
export function formatTimeRemaining(deadline: string, now: number): string {
  const remaining = Math.max(0, Math.ceil((Date.parse(deadline) - now) / 1000));
  if (!Number.isFinite(remaining) || remaining === 0)
    return "0 seconds remaining";
  const end = new Date(now + remaining * 1000);
  let cursor = new Date(now);
  /** Clamp month-end dates so Jan 31 + one month is February's last day, not a day in March. */
  function advance(months: number) {
    const d = new Date(cursor);
    const day = d.getUTCDate();
    d.setUTCDate(1);
    d.setUTCMonth(d.getUTCMonth() + months);
    const last = new Date(
      Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 0),
    ).getUTCDate();
    d.setUTCDate(Math.min(day, last));
    return d;
  }
  let years = Math.max(0, end.getUTCFullYear() - cursor.getUTCFullYear());
  while (years && advance(years * 12).getTime() > end.getTime()) years--;
  cursor = advance(years * 12);
  let months = Math.max(
    0,
    (end.getUTCFullYear() - cursor.getUTCFullYear()) * 12 +
      end.getUTCMonth() -
      cursor.getUTCMonth(),
  );
  while (months && advance(months).getTime() > end.getTime()) months--;
  cursor = advance(months);
  let seconds = Math.max(
    0,
    Math.round((end.getTime() - cursor.getTime()) / 1000),
  );
  const days = Math.floor(seconds / 86400);
  seconds %= 86400;
  const hours = Math.floor(seconds / 3600);
  seconds %= 3600;
  const minutes = Math.floor(seconds / 60);
  seconds %= 60;
  const values = [years, months, days, hours, minutes, seconds];
  const names = ["year", "month", "day", "hour", "minute", "second"];
  const first = values.findIndex((value) => value > 0);
  return (
    values
      .slice(first)
      .map(
        (value, index) =>
          `${value} ${names[first + index]}${value === 1 ? "" : "s"}`,
      )
      .join(", ") + " remaining"
  );
}
