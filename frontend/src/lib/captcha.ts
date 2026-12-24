const SITE_KEY = process.env.NEXT_PUBLIC_RECAPTCHA_SITE_KEY;

declare global {
  interface Window {
    grecaptcha?: {
      ready(callback: () => void): void;
      execute(siteKey: string, options: { action: string }): Promise<string>;
    };
  }
}

let loading: Promise<void> | null = null;

function loadScript(): Promise<void> {
  loading ??= new Promise((resolve, reject) => {
    const script = document.createElement("script");
    script.src = `https://www.google.com/recaptcha/api.js?render=${SITE_KEY}`;
    script.onload = () => resolve();
    script.onerror = () => {
      loading = null;
      reject(new Error("Không tải được bước chống spam. Vui lòng thử lại."));
    };
    document.head.append(script);
  });
  return loading;
}

/** Undefined while reCAPTCHA is not configured; the API then relies on its rate limit and honeypot. */
export async function captchaToken(action: string): Promise<string | undefined> {
  if (!SITE_KEY) return undefined;
  await loadScript();
  const recaptcha = window.grecaptcha!;
  await new Promise<void>((resolve) => recaptcha.ready(resolve));
  return recaptcha.execute(SITE_KEY, { action });
}
