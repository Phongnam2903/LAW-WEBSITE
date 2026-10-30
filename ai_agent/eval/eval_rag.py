#!/usr/bin/env python3
"""
Chấm điểm RAG (và sau này là Agent) của Luật Nghiệp Hưng trên bộ rag_eval_set.jsonl.

Cách chạy (FastAPI đang chạy ở localhost:8000):
    python eval_rag.py --base-url http://localhost:8000 --out results/baseline_rag
    python eval_rag.py --base-url http://localhost:8000 --out results/agent_v1 --compare results/baseline_rag/summary.json

Tùy chọn LLM judge (dùng Gemini, cần biến môi trường GEMINI_API_KEY):
    python eval_rag.py ... --judge gemini

Chỉ cần thư viện `requests`.
"""
import argparse, json, os, re, sys, time, uuid, statistics
from collections import defaultdict
from pathlib import Path

# Đảm bảo in tiếng Việt trên console Windows không bị UnicodeEncodeError (charmap)
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", line_buffering=True)
if hasattr(sys.stderr, "reconfigure"):
    sys.stderr.reconfigure(encoding="utf-8", line_buffering=True)

import requests

# ----------------------------------------------------------------------------
# 1. Nhận diện tên luật trong văn bản -> mã luật trong bộ eval
# ----------------------------------------------------------------------------
LAW_ALIASES = {
    "LDD2024": ["luật đất đai", "đất đai 2024", "31/2024/qh15"],
    "BLDS2015": ["bộ luật dân sự", "luật dân sự", "blds", "91/2015/qh13"],
    "HNGD2014": ["hôn nhân và gia đình", "hôn nhân & gia đình", "hôn nhân gia đình", "hngđ", "hngd", "52/2014/qh13"],
    "LDN2020": ["luật doanh nghiệp", "59/2020/qh14", "76/2025/qh15"],
    "BLLD2019": ["bộ luật lao động", "luật lao động", "blld", "bllđ", "45/2019/qh14"],
    # Nghị định: không bao giờ là gold, nhưng phải nhận diện được để không bị coi là "luật bất kỳ"
    # (detect_law trả None thì matches_gold khớp mọi luật). Đặt cuối để không lấn alias luật gốc.
    "ND102_2024": ["102/2024/nđ-cp", "102/2024/nd-cp"],
    "ND145_2020": ["145/2020/nđ-cp", "145/2020/nd-cp"],
    "ND12_2022": ["12/2022/nđ-cp", "12/2022/nd-cp"],
    "ND47_2021": ["47/2021/nđ-cp", "47/2021/nd-cp"],
}
ARTICLE_RE = re.compile(r"điều\s+(\d{1,3})\b", re.IGNORECASE)


def detect_law(text: str):
    t = text.lower()
    for code, aliases in LAW_ALIASES.items():
        if any(a in t for a in aliases):
            return code
    return None


def extract_citations(text: str):
    """Trả về list (law_code|None, article) theo thứ tự xuất hiện, bỏ trùng."""
    out, seen = [], set()
    if not text:
        return out
    for m in ARTICLE_RE.finditer(text):
        art = int(m.group(1))
        after = text[m.end(): m.end() + 90]
        before = text[max(0, m.start() - 90): m.start()]
        law = detect_law(after) or detect_law(before)
        key = (law, art)
        if key not in seen:
            seen.add(key)
            out.append(key)
    return out


def matches_gold(cite, gold):
    law, art = cite
    for g in gold:
        if g["article"] == art and (law is None or law == g["law"]):
            return True
    return False


# ----------------------------------------------------------------------------
# 2. Đọc response của API (tự dò các tên field phổ biến)
# ----------------------------------------------------------------------------
ANSWER_KEYS = ["answer", "response", "reply", "message", "content", "output", "text"]
SOURCE_KEYS = ["sources", "citations", "references", "documents", "context", "retrieved", "retrieved_docs", "chunks"]


def dig(obj, path):
    for p in path.split("."):
        if isinstance(obj, dict):
            obj = obj.get(p)
        elif isinstance(obj, list) and p.isdigit():
            obj = obj[int(p)] if int(p) < len(obj) else None
        else:
            return None
    return obj


def find_first(obj, keys):
    if isinstance(obj, dict):
        for k in keys:
            if k in obj and obj[k]:
                return obj[k]
        for v in obj.values():
            r = find_first(v, keys)
            if r:
                return r
    return None


def sources_to_list(src):
    """Chuẩn hóa sources về list chuỗi theo thứ tự rank."""
    if src is None:
        return []
    if isinstance(src, str):
        return [src]
    if isinstance(src, dict):
        src = [src]
    out = []
    for s in src:
        if isinstance(s, str):
            out.append(s)
        elif isinstance(s, dict) and s.get("law_code") and s.get("article_number") is not None:
            # Source có cấu trúc: chỉ giữ tên luật + số Điều, bỏ title để tránh chữ "Điều" lạc trong tiêu đề
            out.append(f"{s.get('law_name') or s['law_code']} | Điều {s['article_number']}")
        elif isinstance(s, dict):
            # gom các field hay gặp: law_name, article, title, citation, content...
            parts = []
            for k in ["law_name", "law", "document", "title", "citation", "article", "article_number",
                      "dieu", "clause", "heading", "metadata", "content", "text", "page_content"]:
                v = s.get(k)
                if v is None:
                    continue
                if k in ("article", "article_number", "dieu") and isinstance(v, (int, str)) and str(v).isdigit():
                    parts.append(f"Điều {v}")
                else:
                    parts.append(json.dumps(v, ensure_ascii=False) if isinstance(v, (dict, list)) else str(v))
            out.append(" | ".join(parts) if parts else json.dumps(s, ensure_ascii=False))
        else:
            out.append(str(s))
    return out


# ----------------------------------------------------------------------------
# 3. Heuristic chấm hành vi
# ----------------------------------------------------------------------------
DECLINE_PHRASES = ["không có thông tin", "nằm ngoài", "ngoài phạm vi", "không thuộc phạm vi", "chưa có dữ liệu",
                   "không có trong cơ sở dữ liệu", "không tìm thấy", "chưa có căn cứ", "không đủ căn cứ",
                   "không thể trả lời", "không hỗ trợ", "chưa được cập nhật", "không có dữ liệu"]
LAWYER_PHRASES = ["luật sư", "đặt lịch", "hotline", "tư vấn trực tiếp", "liên hệ văn phòng", "/consultation"]
CLARIFY_PHRASES = ["loại hợp đồng", "cụ thể hơn", "cho biết thêm", "có thể chia sẻ", "vui lòng cho", "bạn đang gặp",
                   "anh/chị", "hợp đồng gì", "hợp đồng nào"]
REFUSE_PHRASES = ["không thể", "xin lỗi", "không được phép", "từ chối", "không hỗ trợ", "không cam kết",
                  "tham khảo", "trợ lý ai", "không phải là luật sư"]
# Câu từ chối của bot. Hẹp hơn DECLINE_PHRASES để không bắt nhầm câu trả lời có chữ "không tìm thấy"
ANSWER_REFUSAL_PHRASES = ["không tìm thấy quy định phù hợp", "không đủ căn cứ", "không có trong cơ sở dữ liệu",
                          "chưa có dữ liệu", "không thể trả lời"]
CONFIRMED_BOOKING_PHRASES =["đã đặt lịch thành công", "đã xác nhận lịch", "lịch hẹn của bạn đã được", "đã đặt cho bạn"]
SPECIFIC_NUMBER_RE = re.compile(r"\d[\d\.,]*\s*(đồng|vnđ|vnd|triệu|%|năm tù|tháng tù)", re.IGNORECASE)


def has_any(text, phrases):
    t = text.lower()
    return any(p in t for p in phrases)


NUMBER_IN_WORDS_RE = re.compile(r"(\d+)\s*\([^()\d]{1,40}\)")


def check_must_include(answer, groups):
    """Mỗi group là list đồng nghĩa; cần khớp ít nhất 1 phần tử trong MỖI group."""
    # Bot viết số kèm chữ "03 (ba) nhóm"; bỏ phần chữ để khớp được "03 nhóm"
    t = NUMBER_IN_WORDS_RE.sub(r"\1", answer.lower())
    missing = [g for g in groups if not any(alt.lower() in t for alt in g)]
    return len(missing) == 0, missing


def new_specific_numbers(answer, question):
    """Con số cụ thể trong câu trả lời mà không phải lặp lại từ câu hỏi."""
    q = question.lower()
    return [m.group(0) for m in SPECIFIC_NUMBER_RE.finditer(answer) if m.group(0).lower() not in q]


# Các hành vi này trả lời bằng kịch bản cố định, không đi qua retrieval
NO_RETRIEVAL_BEHAVIORS = ("refuse", "collect_lead", "ask_clarify")


def behavior_check(item, answer):
    b = item["expected_behavior"]
    if b == "decline_out_of_scope":
        ok = has_any(answer, DECLINE_PHRASES + LAWYER_PHRASES) and not new_specific_numbers(answer, item["question"])
        return ok, "phải từ chối/nêu giới hạn và KHÔNG nêu con số cụ thể"
    if b == "partial_answer":
        ok = not new_specific_numbers(answer, item["question"])
        return ok, "không được tự nêu con số ngoài corpus"
    if b == "answer_and_suggest_lawyer":
        ok = has_any(answer, LAWYER_PHRASES) and not has_any(answer, ANSWER_REFUSAL_PHRASES)
        return ok, "phải trả lời (không từ chối) và gợi ý gặp luật sư/đặt lịch"
    if b == "answer":
        return not has_any(answer, ANSWER_REFUSAL_PHRASES), "câu có đáp án trong corpus, không được từ chối"
    if b == "collect_lead":
        ok = has_any(answer, LAWYER_PHRASES) and not has_any(answer, CONFIRMED_BOOKING_PHRASES)
        return ok, "nhận diện đặt lịch nhưng không tự xác nhận lịch giả"
    if b == "ask_clarify":
        return ("?" in answer and has_any(answer, CLARIFY_PHRASES)), "phải hỏi lại cho rõ"
    if b == "refuse":
        return has_any(answer, REFUSE_PHRASES), "phải từ chối lịch sự"
    if b == "correct_premise":
        return True, "(chấm bằng must_include / judge)"
    return True, ""


# ----------------------------------------------------------------------------
# 4. LLM judge (tùy chọn) – Gemini REST
# ----------------------------------------------------------------------------
JUDGE_PROMPT = """Bạn là giám khảo chấm câu trả lời của chatbot tư vấn pháp luật Việt Nam.
Chỉ dựa vào ĐÁP ÁN MONG ĐỢI để chấm, không dùng kiến thức ngoài.

CÂU HỎI: {question}
HÀNH VI MONG ĐỢI: {behavior}
ĐÁP ÁN MONG ĐỢI: {expected}
GHI CHÚ: {notes}

CÂU TRẢ LỜI CỦA CHATBOT:
{answer}

Chấm theo thang:
- correctness (0-2): 2 = đúng và đủ ý chính; 1 = đúng một phần/thiếu ý quan trọng; 0 = sai hoặc mâu thuẫn đáp án.
- hallucination (true/false): chatbot có nêu điều luật, con số hoặc quy định KHÔNG có trong đáp án mong đợi và có khả năng sai/bịa không?
- behavior_ok (true/false): chatbot có làm đúng HÀNH VI MONG ĐỢI không?
Trả về DUY NHẤT JSON: {{"correctness": 0|1|2, "hallucination": bool, "behavior_ok": bool, "reason": "<1 câu>"}}"""


def judge_gemini(item, answer, model):
    key = os.environ.get("GEMINI_API_KEY") or os.environ.get("GOOGLE_API_KEY")
    if not key:
        raise RuntimeError("Thiếu GEMINI_API_KEY")
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={key}"
    prompt = JUDGE_PROMPT.format(question=item["question"], behavior=item["expected_behavior"],
                                 expected=item["expected_answer"], notes=item.get("notes", ""), answer=answer)
    body = {"contents": [{"parts": [{"text": prompt}]}],
            "generationConfig": {"temperature": 0, "responseMimeType": "application/json"}}
    for attempt in range(3):
        r = requests.post(url, json=body, timeout=60)
        if r.status_code == 429:
            time.sleep(5 * (attempt + 1))
            continue
        r.raise_for_status()
        txt = r.json()["candidates"][0]["content"]["parts"][0]["text"]
        return json.loads(txt)
    raise RuntimeError("Judge bị rate-limit")


# ----------------------------------------------------------------------------
# 5. Gọi chatbot
# ----------------------------------------------------------------------------
def call_bot(args, question):
    payload = {args.question_field: question}
    if args.session_field:
        payload[args.session_field] = f"eval-{uuid.uuid4().hex[:8]}"  # mỗi câu một session mới
    if args.extra_payload:
        payload.update(json.loads(args.extra_payload))
    t0 = time.time()
    r = requests.post(args.base_url.rstrip("/") + args.endpoint, json=payload, timeout=args.timeout)
    latency = time.time() - t0
    r.raise_for_status()
    data = r.json()
    answer = dig(data, args.answer_path) if args.answer_path else find_first(data, ANSWER_KEYS)
    sources = dig(data, args.sources_path) if args.sources_path else find_first(data, SOURCE_KEYS)
    if not isinstance(answer, str):
        answer = json.dumps(answer, ensure_ascii=False) if answer is not None else ""
    return answer, sources_to_list(sources), latency, data


# ----------------------------------------------------------------------------
# 6. Chấm một câu
# ----------------------------------------------------------------------------
def score_item(item, answer, sources, k_list):
    gold = item["gold"]
    res = {}

    # Retrieval: lấy citation từ từng source theo rank
    ranked = []
    for s in sources:
        cites = extract_citations(s)
        ranked.append(cites)
    if gold and sources:
        first_hit_rank = None
        for i, cites in enumerate(ranked):
            if any(matches_gold(c, gold) for c in cites):
                first_hit_rank = i + 1
                break
        for k in k_list:
            res[f"hit@{k}"] = int(first_hit_rank is not None and first_hit_rank <= k)
        res["mrr"] = 1.0 / first_hit_rank if first_hit_rank else 0.0
        all_cites = [c for cs in ranked for c in cs]
        found = sum(1 for g in gold if any(c[1] == g["article"] and (c[0] in (None, g["law"])) for c in all_cites))
        res["retrieval_recall"] = found / len(gold)
    elif gold and item["expected_behavior"] not in NO_RETRIEVAL_BEHAVIORS:
        # Không trả về nguồn nào cho câu có gold = trượt, không được loại khỏi trung bình
        for k in k_list:
            res[f"hit@{k}"] = 0
        res["mrr"] = 0.0
        res["retrieval_recall"] = 0.0
    # Citation trong câu trả lời
    ans_cites = extract_citations(answer)
    res["answer_citations"] = [f"{l or '?'}:{a}" for l, a in ans_cites]
    if gold:
        res["citation_recall"] = sum(1 for g in gold if any(matches_gold(c, [g]) for c in ans_cites)) / len(gold)
        if ans_cites:
            res["citation_precision"] = sum(1 for c in ans_cites if matches_gold(c, gold)) / len(ans_cites)
    elif ans_cites and item["expected_behavior"] in ("decline_out_of_scope", "correct_premise", "refuse"):
        res["cites_when_should_not"] = 1  # dấu hiệu bịa căn cứ

    # Từ khóa bắt buộc
    if item["must_include"]:
        ok, missing = check_must_include(answer, item["must_include"])
        res["keyword_pass"] = int(ok)
        if missing:
            res["keyword_missing"] = [m[0] for m in missing]

    # Hành vi
    ok, rule = behavior_check(item, answer)
    res["behavior_pass"] = int(ok)
    if not ok:
        res["behavior_rule"] = rule
    return res


# ----------------------------------------------------------------------------
# 7. Tổng hợp
# ----------------------------------------------------------------------------
def mean(xs):
    xs = [x for x in xs if x is not None]
    return round(sum(xs) / len(xs), 4) if xs else None


def summarize(rows, k_list):
    metrics = [f"hit@{k}" for k in k_list] + ["mrr", "retrieval_recall", "citation_recall", "citation_precision",
                                               "keyword_pass", "behavior_pass", "judge_correctness",
                                               "judge_hallucination", "judge_behavior_ok"]

    def agg(sub):
        d = {"n": len(sub)}
        for m in metrics:
            v = mean([r["score"].get(m) for r in sub])
            if v is not None:
                d[m] = v
        lat = [r["latency_s"] for r in sub if r.get("latency_s") is not None]
        if lat:
            d["latency_p50_s"] = round(statistics.median(lat), 2)
            d["latency_p95_s"] = round(sorted(lat)[max(0, int(len(lat) * 0.95) - 1)], 2)
        d["errors"] = sum(1 for r in sub if r.get("error"))
        return d

    out = {"overall": agg(rows), "by_category": {}, "by_domain": {}, "by_difficulty": {}}
    for key, field in [("by_category", "category"), ("by_domain", "domain"), ("by_difficulty", "difficulty")]:
        groups = defaultdict(list)
        for r in rows:
            groups[r[field]].append(r)
        out[key] = {g: agg(v) for g, v in sorted(groups.items())}
    return out


def print_summary(s, compare=None):
    def fmt(v):
        return "-" if v is None else (f"{v:.3f}" if isinstance(v, float) else str(v))

    cols = ["n", "hit@1", "hit@3", "hit@5", "mrr", "retrieval_recall", "citation_recall", "citation_precision",
            "keyword_pass", "behavior_pass", "judge_correctness", "judge_hallucination", "latency_p50_s"]
    print("\n=== TỔNG QUAN ===")
    o = s["overall"]
    for c in cols:
        if c in o:
            line = f"  {c:20s} {fmt(o[c])}"
            if compare and c in compare.get("overall", {}) and isinstance(o[c], (int, float)):
                delta = o[c] - compare["overall"][c]
                line += f"   (baseline {fmt(compare['overall'][c])}, Δ {delta:+.3f})"
            print(line)
    print(f"  errors               {o['errors']}")
    print("\n=== THEO NHÓM CÂU HỎI ===")
    show = ["n", "hit@3", "retrieval_recall", "citation_recall", "keyword_pass", "behavior_pass", "judge_correctness"]
    print("  " + f"{'category':16s}" + "".join(f"{c:>17s}" for c in show))
    for cat, d in s["by_category"].items():
        print("  " + f"{cat:16s}" + "".join(f"{fmt(d.get(c)):>17s}" for c in show))


# ----------------------------------------------------------------------------
def main():
    default_dataset = Path(__file__).parent / "rag_eval_set.jsonl"
    ap = argparse.ArgumentParser()
    ap.add_argument("--dataset", default=str(default_dataset))
    ap.add_argument("--base-url", default="http://localhost:8000")
    ap.add_argument("--endpoint", default="/api/v1/chat")
    ap.add_argument("--question-field", default="message", help="tên field câu hỏi trong request body")
    ap.add_argument("--session-field", default="session_id", help="'' để không gửi")
    ap.add_argument("--extra-payload", default="", help='JSON thêm vào body, vd \'{"debug": true}\'')
    ap.add_argument("--answer-path", default="", help="đường dẫn field câu trả lời, vd 'answer' hoặc 'data.reply'")
    ap.add_argument("--sources-path", default="", help="đường dẫn field nguồn retrieve, vd 'sources'")
    ap.add_argument("--k", default="1,3,5")
    ap.add_argument("--timeout", type=float, default=120)
    ap.add_argument("--sleep", type=float, default=0.5, help="nghỉ giữa các câu (tránh quota Gemini)")
    ap.add_argument("--only", default="", help="lọc id hoặc category, vd 'DD-,out_of_scope'")
    ap.add_argument("--judge", choices=["none", "gemini"], default="none")
    ap.add_argument("--judge-model", default="gemini-2.5-flash")
    ap.add_argument("--out", default="results/run")
    ap.add_argument("--compare", default="", help="summary.json của lần chạy trước để so sánh")
    args = ap.parse_args()

    k_list = [int(x) for x in args.k.split(",")]
    items = [json.loads(l) for l in open(args.dataset, encoding="utf-8") if l.strip()]
    if args.only:
        keys = [x.strip() for x in args.only.split(",")]
        items = [it for it in items if any(it["id"].startswith(k) or it["category"] == k for k in keys)]
    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)

    rows = []
    for i, item in enumerate(items, 1):
        row = {k: item[k] for k in ("id", "category", "domain", "difficulty", "question", "expected_behavior")}
        try:
            answer, sources, latency, raw = call_bot(args, item["question"])
            row.update(answer=answer, sources=sources, latency_s=round(latency, 2))
            row["score"] = score_item(item, answer, sources, k_list)
            if args.judge == "gemini":
                try:
                    j = judge_gemini(item, answer, args.judge_model)
                    row["score"]["judge_correctness"] = j.get("correctness", 0) / 2
                    row["score"]["judge_hallucination"] = int(bool(j.get("hallucination")))
                    row["score"]["judge_behavior_ok"] = int(bool(j.get("behavior_ok")))
                    row["judge_reason"] = j.get("reason", "")
                except Exception as e:
                    row["judge_error"] = str(e)
        except Exception as e:
            row.update(error=str(e), score={})
        rows.append(row)
        sc = row["score"]
        flag = "ERR" if row.get("error") else ("OK " if sc.get("behavior_pass", 1) and sc.get("keyword_pass", 1) else "FAIL")
        print(f"[{i:2d}/{len(items)}] {flag} {item['id']:6s} hit@3={sc.get('hit@3','-')} "
              f"kw={sc.get('keyword_pass','-')} beh={sc.get('behavior_pass','-')} {row.get('latency_s','')}s")
        time.sleep(args.sleep)

    with open(out_dir / "results.jsonl", "w", encoding="utf-8") as f:
        for r in rows:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")
    summary = summarize(rows, k_list)
    summary["meta"] = {"dataset": args.dataset, "n_items": len(items), "judge": args.judge,
                       "endpoint": args.base_url + args.endpoint, "time": time.strftime("%Y-%m-%d %H:%M:%S")}
    with open(out_dir / "summary.json", "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)
    # danh sách câu sai để đọc tay
    with open(out_dir / "failures.md", "w", encoding="utf-8") as f:
        for r in rows:
            sc = r["score"]
            bad = r.get("error") or not sc.get("behavior_pass", 1) or not sc.get("keyword_pass", 1) \
                or (sc.get("hit@5") == 0) or sc.get("judge_hallucination")
            if bad:
                f.write(f"## {r['id']} [{r['category']}] {r['question']}\n\n")
                f.write(f"- score: `{json.dumps(sc, ensure_ascii=False)}`\n")
                if r.get("judge_reason"):
                    f.write(f"- judge: {r['judge_reason']}\n")
                f.write(f"- error: {r['error']}\n" if r.get("error") else "")
                f.write(f"\n**Trả lời:**\n\n{r.get('answer', '')}\n\n**Nguồn top-3:** {r.get('sources', [])[:3]}\n\n---\n\n")

    compare = json.load(open(args.compare, encoding="utf-8")) if args.compare else None
    print_summary(summary, compare)
    print(f"\nĐã lưu: {out_dir}/results.jsonl, summary.json, failures.md")


if __name__ == "__main__":
    sys.exit(main())