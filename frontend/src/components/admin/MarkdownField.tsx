"use client";

import { useState } from "react";
import { ImageUpload } from "@/components/admin/ImageUpload";
import { inputClass } from "@/components/admin/ui";
import { Markdown } from "@/components/ui/Markdown";

export function MarkdownField({ label, value, onChange, rows = 8, maxLength = 15000, images = false }: {
  label: string;
  value: string;
  onChange: (value: string) => void;
  rows?: number;
  maxLength?: number;
  images?: boolean;
}) {
  const [preview, setPreview] = useState(false);
  return (
    <div>
      <div className="mb-1 flex items-end justify-between gap-2">
        <span className="text-sm font-medium text-navy-900">{label}</span>
        <div className="flex items-center gap-3 text-sm">
          {images && !preview && (
            <ImageUpload label="Chèn ảnh" onUploaded={(url) => onChange(`${value}\n\n![Mô tả ảnh](${url})\n`)} />
          )}
          <button type="button" onClick={() => setPreview(!preview)} className="text-navy-700 underline">
            {preview ? "Soạn thảo" : "Xem trước"}
          </button>
        </div>
      </div>
      {preview ? (
        <div className="rounded-lg border border-neutral-300 p-4"><Markdown>{value}</Markdown></div>
      ) : (
        <textarea
          aria-label={label}
          rows={rows}
          maxLength={maxLength}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          className={`${inputClass} font-mono`}
        />
      )}
      <p className="mt-1 text-xs text-charcoal-600">Hỗ trợ Markdown: ## tiêu đề, **in đậm**, - danh sách, [liên kết](https://...)</p>
    </div>
  );
}
