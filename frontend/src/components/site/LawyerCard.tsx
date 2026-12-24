import Image from "next/image";
import Link from "next/link";
import { UserRound } from "lucide-react";
import { mediaUrl } from "@/services/public-content";
import type { PublicLawyer } from "@/types/content";

export function Portrait({ lawyer, className }: { lawyer: PublicLawyer; className: string }) {
  return (
    <div className={`relative overflow-hidden bg-neutral-100 ${className}`}>
      {lawyer.portraitUrl ? (
        <Image
          src={mediaUrl(lawyer.portraitUrl)}
          alt={`Ảnh chân dung ${lawyer.name}`}
          fill
          unoptimized
          className="object-cover"
        />
      ) : (
        <UserRound className="absolute inset-0 m-auto h-16 w-16 text-neutral-300" aria-hidden="true" />
      )}
    </div>
  );
}

export function LawyerCard({ lawyer }: { lawyer: PublicLawyer }) {
  return (
    <Link
      href={`/lawyers/${lawyer.slug}`}
      className="group overflow-hidden rounded-xl border border-neutral-300 bg-white transition-shadow hover:shadow-md"
    >
      <Portrait lawyer={lawyer} className="aspect-4/3 w-full" />
      <div className="p-5">
        <h3 className="font-serif text-lg font-semibold text-navy-900 group-hover:underline">{lawyer.name}</h3>
        {lawyer.professionalTitle && <p className="mt-1 text-sm text-charcoal-600">{lawyer.professionalTitle}</p>}
        <p className="mt-3 text-xs text-charcoal-600">{lawyer.practiceAreas.join(" · ")}</p>
      </div>
    </Link>
  );
}
