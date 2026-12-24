"use client";

import { createContext, useContext } from "react";
import type { AuthUser } from "@/types/admin";

export const SessionContext = createContext<AuthUser | null>(null);

/** The signed-in user. Only for components inside AdminShell, which waits for the session first. */
export function useUser(): AuthUser {
  const user = useContext(SessionContext);
  if (!user) throw new Error("useUser must be used inside AdminShell");
  return user;
}
