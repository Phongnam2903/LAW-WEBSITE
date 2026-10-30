"""Ánh xạ số hiệu văn bản quy phạm pháp luật sang law_code và law_name chuẩn."""

import json
import re
from functools import lru_cache
from pathlib import Path

SUPERSEDED_LAWS_FILE = Path(__file__).with_name("superseded_laws.json")

# Bảng ánh xạ số hiệu văn bản sang law_code và law_name (bắt buộc chứa alias trong LAW_ALIASES của eval)
DOCUMENT_REGISTRY: dict[str, dict[str, str]] = {
    "45/2019/QH14": {
        "law_code": "BLLD2019",
        "law_name": "Bộ luật Lao động 2019 (45/2019/QH14)",
    },
    "91/2015/QH13": {
        "law_code": "BLDS2015",
        "law_name": "Bộ luật Dân sự 2015 (91/2015/QH13)",
    },
    "52/2014/QH13": {
        "law_code": "HNGD2014",
        "law_name": "Luật Hôn nhân và gia đình 2014 (52/2014/QH13)",
    },
    "59/2020/QH14": {
        "law_code": "LDN2020",
        "law_name": "Luật Doanh nghiệp 2020 (59/2020/QH14)",
    },
    "31/2024/QH15": {
        "law_code": "LDD2024",
        "law_name": "Luật Đất đai 2024 (31/2024/QH15)",
    },
    "102/2024/ND-CP": {
        "law_code": "ND102_2024",
        "law_name": "Nghị định 102/2024/NĐ-CP",
    },
    "145/2020/ND-CP": {
        "law_code": "ND145_2020",
        "law_name": "Nghị định 145/2020/NĐ-CP",
    },
    "12/2022/ND-CP": {
        "law_code": "ND12_2022",
        "law_name": "Nghị định 12/2022/NĐ-CP",
    },
    "47/2021/ND-CP": {
        "law_code": "ND47_2021",
        "law_name": "Nghị định 47/2021/NĐ-CP",
    },
}


def normalize_doc_code(raw_code: str) -> str:
    """Chuẩn hóa ký tự số hiệu văn bản (xử lý ký tự Unicode Đ/đ hoặc lỗi font ASCII)."""
    if not raw_code:
        return ""
    code = raw_code.strip().upper().replace("Đ", "D").replace("NĐ-CP", "ND-CP").replace("N-CP", "ND-CP")
    return re.sub(r"N[^A-Z0-9]?CP", "ND-CP", code)


def resolve_law_info(doc_code: str, chunk_id: str = "") -> dict[str, str]:
    """Tra cứu law_code và law_name từ document_code hoặc chunk_id.

    Không dùng heuristic parse breadcrumbs.
    """
    clean_code = normalize_doc_code(doc_code)
    if clean_code in DOCUMENT_REGISTRY:
        return DOCUMENT_REGISTRY[clean_code]

    if chunk_id:
        clean_cid = normalize_doc_code(chunk_id)
        for reg_key, info in DOCUMENT_REGISTRY.items():
            if reg_key in clean_cid:
                return info

    return {
        "law_code": "UNKNOWN",
        "law_name": doc_code or "Văn bản pháp luật",
    }


@lru_cache(maxsize=1)
def load_superseded_laws() -> list[dict[str, str]]:
    """Danh sách văn bản đã hết hiệu lực và văn bản thay thế."""
    return json.loads(SUPERSEDED_LAWS_FILE.read_text(encoding="utf-8"))


def find_superseded_laws(query: str) -> list[dict[str, str]]:
    """Các văn bản hết hiệu lực được nhắc đến trong câu hỏi."""
    # "Luật Đất đai năm 2013" -> "luật đất đai 2013"
    text = re.sub(r"\bnăm\s+(?=\d{4}\b)", "", query.lower())
    text = re.sub(r"\s+", " ", text)
    return [law for law in load_superseded_laws() if any(alias in text for alias in law["aliases"])]
