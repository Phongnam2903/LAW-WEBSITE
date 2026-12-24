function requireEnv(name: string, value: string | undefined): string {
  if (!value) {
    throw new Error(`Missing required environment variable: ${name}`);
  }
  return value;
}

const apiBaseUrl = requireEnv(
  "NEXT_PUBLIC_API_BASE_URL",
  process.env.NEXT_PUBLIC_API_BASE_URL
);

export const env = {
  /** The API as the visitor's browser reaches it. */
  apiBaseUrl,
  /** The API as this server reaches it, e.g. http://backend:8080 inside Docker. Server-side only. */
  apiInternalUrl: process.env.API_INTERNAL_URL || apiBaseUrl,
  aiAgentUrl: process.env.AI_AGENT_URL || "http://127.0.0.1:8000",
};
