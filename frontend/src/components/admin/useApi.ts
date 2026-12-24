"use client";

import { useCallback, useEffect, useState } from "react";
import { authorized } from "@/services/auth";

function messageOf(cause: unknown): string {
  return cause instanceof Error ? cause.message : "Đã xảy ra lỗi. Vui lòng thử lại.";
}

/** Loads `path` as the signed-in user; a null path loads nothing. Answers to an older path are dropped. */
export function useApi<T>(path: string | null) {
  const [state, setState] = useState<{ path: string | null; data?: T; error?: string }>({ path: null });
  const [version, setVersion] = useState(0);

  useEffect(() => {
    if (!path) return;
    let active = true;
    authorized<T>(path).then(
      (data) => active && setState({ path, data }),
      (cause) => active && setState({ path, error: messageOf(cause) })
    );
    return () => {
      active = false;
    };
  }, [path, version]);

  const current = state.path === path;
  return {
    data: current ? state.data : undefined,
    error: current ? state.error : undefined,
    loading: path !== null && !current,
    reload: useCallback(() => setVersion((v) => v + 1), []),
  };
}

/** Runs one change at a time and keeps its error for display. Resolves to false when it failed. */
export function useAction() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function run(action: () => Promise<unknown>): Promise<boolean> {
    setBusy(true);
    setError("");
    try {
      await action();
      return true;
    } catch (cause) {
      setError(messageOf(cause));
      return false;
    } finally {
      setBusy(false);
    }
  }

  return { busy, error, run };
}

export function queryString(params: Record<string, string | number | undefined>): string {
  const entries = Object.entries(params).filter(([, value]) => value !== undefined && value !== "");
  return entries.length === 0 ? "" : `?${new URLSearchParams(entries.map(([k, v]) => [k, String(v)]))}`;
}
