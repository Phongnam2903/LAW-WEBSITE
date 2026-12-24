import ReactMarkdown, { defaultUrlTransform } from "react-markdown";
import { env } from "@/config/env";

/** Uploaded images are stored with a path relative to the API. */
function resolveUrl(url: string): string {
  return defaultUrlTransform(url.startsWith("/api/v1/media/") ? `${env.apiBaseUrl}${url}` : url);
}

/** Raw HTML in the source is shown as text, not rendered (react-markdown's default). */
export function Markdown({ children }: { children: string }) {
  return (
    <div className="prose-legal">
      <ReactMarkdown urlTransform={resolveUrl}>{children}</ReactMarkdown>
    </div>
  );
}
