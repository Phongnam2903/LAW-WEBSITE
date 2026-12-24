import { apiRequest, type ApiRequestOptions } from "@/services/api-client";

/** Clients are recognized by an HttpOnly cookie that only the portal routes receive. */
export function portalRequest<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  return apiRequest<T>(`/portal${path}`, { ...options, credentials: "include" });
}
