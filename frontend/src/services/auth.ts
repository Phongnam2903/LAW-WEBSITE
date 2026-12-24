import { env } from "@/config/env";
import { ApiError, apiRequest, type ApiRequestOptions } from "@/services/api-client";
import type { AuthUser, TokenResponse } from "@/types/admin";

/**
 * The access token lives only in this module's memory; the refresh token is an HttpOnly cookie that
 * scripts cannot read. A reload therefore starts with `restoreSession()`.
 */
let accessToken: string | null = null;
let refreshing: Promise<AuthUser> | null = null;

function openSession(session: TokenResponse): AuthUser {
  accessToken = session.accessToken;
  return session.user;
}

/** Accounts with two-factor sign-in answer 401 `two_factor_required` until `code` comes along. */
export async function login(email: string, password: string, code?: string): Promise<AuthUser> {
  return openSession(
    await apiRequest<TokenResponse>("/auth/login", {
      method: "POST",
      body: { email, password, code },
      credentials: "include",
    })
  );
}

/** A refresh token works once, so refreshes run one at a time, across tabs too. */
export function restoreSession(): Promise<AuthUser> {
  const refresh = async () =>
    openSession(await apiRequest<TokenResponse>("/auth/refresh", { method: "POST", credentials: "include" }));
  refreshing ??= (navigator.locks ? navigator.locks.request("auth-refresh", refresh) : refresh()).finally(() => {
    refreshing = null;
  }) as Promise<AuthUser>;
  return refreshing;
}

export async function logout(): Promise<void> {
  accessToken = null;
  await apiRequest("/auth/logout", { method: "POST", credentials: "include" });
}

export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  openSession(
    await authorized<TokenResponse>("/auth/change-password", {
      method: "POST",
      body: { currentPassword, newPassword },
      credentials: "include",
    })
  );
}

/** Renews the session, or sends the user to sign in again when it is over. */
async function renew(): Promise<void> {
  try {
    await restoreSession();
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      accessToken = null;
      // A full page load on purpose: it also drops everything the workspace holds in memory.
      // eslint-disable-next-line @next/next/no-location-assign-relative-destination
      window.location.assign(`/login?next=${encodeURIComponent(window.location.pathname)}`);
    }
    throw error;
  }
}

export async function freshAccessToken(): Promise<string> {
  await restoreSession();
  return accessToken!;
}

/** Saves a file that only signed-in staff may fetch, so a plain link would not do. */
export async function downloadFile(path: string, name: string): Promise<void> {
  const response = await fetch(`${env.apiBaseUrl}/api/v1${path}`, {
    headers: { Authorization: `Bearer ${await freshAccessToken()}` },
  });
  if (!response.ok) throw new Error("Không tải được tệp. Vui lòng thử lại.");
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement("a");
  link.href = url;
  link.download = name;
  link.click();
  URL.revokeObjectURL(url);
}

/** Calls the API as the signed-in user, renewing an expired access token once. */
export async function authorized<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  if (!accessToken) await renew();
  try {
    return await apiRequest<T>(path, { ...options, accessToken: accessToken! });
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error;
    await renew();
    return apiRequest<T>(path, { ...options, accessToken: accessToken! });
  }
}
