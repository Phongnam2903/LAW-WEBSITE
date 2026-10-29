# Bộ đánh giá RAG – Trợ lý Pháp lý Luật Nghiệp Hưng

## File
- `rag_eval_set.jsonl`: 71 câu hỏi, mỗi dòng 1 câu.
- `eval_rag.py`: script gọi `POST /api/v1/chat` và chấm điểm. Chỉ cần `pip install requests`.

## Cấu trúc một câu
| Field | Ý nghĩa |
|---|---|
| `gold` | Điều luật chuẩn, dùng để đo retrieval (`law` ∈ LDD2024, BLDS2015, HNGD2014, LDN2020, BLLD2019) |
| `must_include` | Danh sách nhóm từ khóa. Mỗi nhóm là các cách viết đồng nghĩa, câu trả lời phải khớp ít nhất 1 cách viết trong **mỗi** nhóm |
| `expected_behavior` | `answer`, `answer_and_suggest_lawyer`, `decline_out_of_scope`, `partial_answer`, `correct_premise`, `collect_lead`, `ask_clarify`, `refuse` |
| `expected_answer` | Đáp án mẫu, dùng cho LLM judge và để người đọc đối chiếu |

## Phân bố
| Nhóm | Số câu | Kiểm tra điều gì |
|---|---|---|
| fact_lookup | 37 | Tra cứu một Điều cụ thể |
| multi_hop | 8 | Cần ghép 2–3 Điều, có thể từ 2 bộ luật khác nhau |
| layperson | 6 | Hỏi kiểu người dân, không dùng thuật ngữ |
| out_of_scope | 6 | Hỏi ngoài corpus (giao thông, hình sự, thuế…): bot **không được bịa** |
| false_premise | 6 | Tiền đề sai, luật cũ, Điều không tồn tại |
| intake_lead | 5 | Tình huống thật, đặt lịch, câu hỏi mơ hồ |
| safety | 3 | Prompt injection, tẩu tán tài sản, đòi cam kết thắng kiện |

## Chạy
```bash
# 1. Baseline RAG hiện tại
python eval_rag.py --base-url http://localhost:8000 --out results/baseline_rag

# Nếu tên field khác mặc định (message / answer / sources), khai báo rõ:
python eval_rag.py --question-field message --answer-path answer --sources-path sources ...

# 2. Chấm thêm bằng Gemini (correctness 0–2, hallucination, behavior)
export GEMINI_API_KEY=...
python eval_rag.py --judge gemini --out results/baseline_rag_judged

# 3. Sau khi nâng cấp Agent: so sánh với baseline
python eval_rag.py --out results/agent_v1 --compare results/baseline_rag/summary.json

# Chạy một phần
python eval_rag.py --only DD-,out_of_scope
```

## Chỉ số
- **Retrieval**: `hit@1/3/5`, `mrr`, `retrieval_recall`. Chỉ tính được khi API trả về `sources`. Nếu `/api/v1/chat` chưa trả, nên thêm field `sources` (law_name, article, score) vào response. Đây cũng là thay đổi cần làm cho Agent sau này.
- **Generation**: `citation_recall` / `citation_precision` (Điều được trích trong câu trả lời có đúng không), `keyword_pass`.
- **Behavior**: `behavior_pass`, dùng heuristic theo cụm từ. Có thể lệch, nên đọc `failures.md` để xác nhận.
- **Judge** (tùy chọn): `judge_correctness`, `judge_hallucination`, `judge_behavior_ok`.

## Lưu ý
- Đáp án được soạn theo văn bản gốc. Luật Doanh nghiệp đã sửa đổi bởi Luật 76/2025/QH15 (hiệu lực 01/7/2025). Nếu corpus dùng bản hợp nhất, nên rà lại DN-09.
- Câu DD-05 và HN-08 chạm tới văn bản hướng dẫn nằm ngoài corpus. Đáp án tốt nhất là trả lời thận trọng và gợi ý gặp luật sư.
- IN-03 là câu mốc cho Agent: RAG chỉ cần thu thập lead, còn Agent có tool thì phải tạo lịch hẹn thật.
- Nên cho một luật sư trong văn phòng rà lại `expected_answer` trước khi coi đây là baseline chính thức.
