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

export async function login(email: string, password: string): Promise<AuthUser> {
  return openSession(
    await apiRequest<TokenResponse>("/auth/login", {
      method: "POST",
      body: { email, password },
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
