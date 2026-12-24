import { SiteFooter } from "@/components/site/SiteFooter";
import { SiteHeader } from "@/components/site/SiteHeader";

// Also covers a page rendered while the API was down: it is retried, not kept.
export const revalidate = 60;

export default function SiteLayout({ children }: { children: React.ReactNode }) {
  return (
    <>
      <SiteHeader />
      <main className="flex-1 bg-neutral-100 text-charcoal-900">{children}</main>
      <SiteFooter />
    </>
  );
}
