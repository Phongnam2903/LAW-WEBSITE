/**
 * Hands a chat over to the consultation form. It goes through sessionStorage, not the URL: legal
 * questions are private and URLs end up in history, server logs and referrers.
 */
const KEY = "consultation-prefill";

export interface ConsultationPrefill {
  practiceArea: string;
  description: string;
}

export function savePrefill(prefill: ConsultationPrefill): void {
  try {
    sessionStorage.setItem(KEY, JSON.stringify(prefill));
  } catch {
    // Storage may be blocked; the form then simply opens empty.
  }
}

/** Reads the hand-over once, so a later visit to the form starts empty. */
export function takePrefill(): ConsultationPrefill | null {
  try {
    const raw = sessionStorage.getItem(KEY);
    sessionStorage.removeItem(KEY);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}
