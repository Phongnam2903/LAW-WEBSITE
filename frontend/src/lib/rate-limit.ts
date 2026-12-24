/**
 * Counts requests in this process's memory. That is enough for the single web server this site runs
 * on; several servers would each allow the limit.
 */
export function rateLimiter(limit: number, windowMs: number) {
  const windows = new Map<string, { count: number; endsAt: number }>();

  /** True when `key` has used up its requests for now. */
  return function isLimited(key: string): boolean {
    const now = Date.now();
    if (windows.size > 10_000) {
      for (const [other, window] of windows) if (window.endsAt <= now) windows.delete(other);
    }
    const current = windows.get(key);
    if (!current || current.endsAt <= now) {
      windows.set(key, { count: 1, endsAt: now + windowMs });
      return false;
    }
    current.count += 1;
    return current.count > limit;
  };
}

/** The address the nearest proxy saw. Entries before the last one come from the caller and can be made up. */
export function clientIp(request: Request): string {
  return request.headers.get("x-forwarded-for")?.split(",").at(-1)?.trim() || "unknown";
}
