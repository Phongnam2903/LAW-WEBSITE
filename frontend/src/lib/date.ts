/** The calendar day in Vietnam as YYYY-MM-DD, whatever the server's or visitor's time zone is. */
export function vietnamDay(date: Date = new Date()): string {
  return date.toLocaleDateString("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" });
}
