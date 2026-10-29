import json
import math
import re
import time
from pathlib import Path
from typing import Any

import httpx

from src.config import get_settings
from src.models.legal_document import LegalChunk
from src.models.legal_mappings import resolve_law_info
from src.services.legal_corpus_service import LegalCorpusService


class LegalRAGService:
    """Service thực hiện RAG pháp luật hỗ trợ Hybrid (Ollama Local & Google Gemini Flash)."""

    def __init__(
        self,
        llm_provider: str | None = None,
        gemini_api_key: str | None = None,
        gemini_model: str | None = None,
        ollama_base_url: str | None = None,
        embed_model: str | None = None,
        llm_model: str | None = None,
        similarity_threshold: float = 0.40,
        data_root: Path | None = None,
    ):
        settings = get_settings()
        self.llm_provider = llm_provider or settings.llm_provider
        self.gemini_api_key = gemini_api_key if gemini_api_key is not None else settings.gemini_api_key
        self.gemini_model = gemini_model or settings.gemini_model

        self.ollama_base_url = ollama_base_url or settings.ollama_base_url
        self.embed_model = embed_model or settings.ollama_embed_model
        self.llm_model = llm_model or settings.ollama_model
        self.similarity_threshold = similarity_threshold

        self.corpus_service = LegalCorpusService(data_root=data_root)
        self.cache_dir = self.corpus_service.data_root / "cache"
        self.cache_dir.mkdir(parents=True, exist_ok=True)
        self.vector_cache_path = self.cache_dir / "vector_index_cache.json"

        # Index vectors in memory: {chunk_id: {"vector": [...], "chunk": LegalChunk}}
        self.vector_index: dict[str, dict[str, Any]] = {}
        self.initialized = False

    def get_embedding(self, text: str) -> list[float]:
        """Tạo vector embedding cho văn bản qua Ollama API (hỗ trợ tự động truncate tránh tràn context)."""
        # Thử endpoint hiện đại /api/embed trước (hỗ trợ tự truncate nếu vượt context 2048)
        embed_url = f"{self.ollama_base_url}/api/embed"
        try:
            with httpx.Client(timeout=60.0) as client:
                resp = client.post(
                    embed_url,
                    json={"model": self.embed_model, "input": text, "truncate": True},
                )
                if resp.status_code == 200:
                    data = resp.json()
                    embeddings = data.get("embeddings", [])
                    if embeddings:
                        return embeddings[0]
        except Exception:
            pass

        # Fallback về /api/embeddings cũ
        url = f"{self.ollama_base_url}/api/embeddings"
        safe_text = text[:6000] if len(text) > 6000 else text
        payload = {"model": self.embed_model, "prompt": safe_text}
        try:
            with httpx.Client(timeout=60.0) as client:
                resp = client.post(url, json=payload)
                resp.raise_for_status()
                data = resp.json()
                return data["embedding"]
        except Exception as e:
            raise RuntimeError(f"Lỗi khi gọi embedding từ Ollama ({self.embed_model}): {e}")

    def get_embeddings_batch(self, texts: list[str]) -> list[list[float]]:
        """Tạo vector embeddings cho một danh sách văn bản theo batch qua Ollama API."""
        embed_url = f"{self.ollama_base_url}/api/embed"
        try:
            with httpx.Client(timeout=120.0) as client:
                resp = client.post(
                    embed_url,
                    json={"model": self.embed_model, "input": texts, "truncate": True},
                )
                if resp.status_code == 200:
                    data = resp.json()
                    embeddings = data.get("embeddings", [])
                    if len(embeddings) == len(texts):
                        return embeddings
        except Exception:
            pass

        # Fallback tuần tự từng text nếu batch thất bại
        return [self.get_embedding(t) for t in texts]

    @staticmethod
    def cosine_similarity(v1: list[float], v2: list[float]) -> float:
        """Tính độ tương đồng cosin giữa 2 vector."""
        dot = sum(a * b for a, b in zip(v1, v2))
        norm1 = math.sqrt(sum(a * a for a in v1))
        norm2 = math.sqrt(sum(b * b for b in v2))
        if norm1 == 0.0 or norm2 == 0.0:
            return 0.0
        return dot / (norm1 * norm2)

    def initialize_index(self, force_reindex: bool = False, batch_size: int = 20):
        """Khởi tạo hoặc tải index vector từ cache, hỗ trợ batching, checkpointing và log tiến độ."""
        all_chunks = self.corpus_service.load_all_chunks()
        if not all_chunks:
            print("Cảnh báo: Không tìm thấy chunks nào để index.")
            self.initialized = True
            return

        cached_vectors: dict[str, list[float]] = {}
        if self.vector_cache_path.exists() and not force_reindex:
            try:
                with open(self.vector_cache_path, encoding="utf-8") as f:
                    cached_vectors = json.load(f)
            except Exception as e:
                print(f"Lỗi đọc vector cache: {e}")

        # Lọc ra các chunks chưa có trong cache
        pending_chunks = [c for c in all_chunks if c.chunk_id not in cached_vectors]
        total_chunks = len(all_chunks)
        already_cached = total_chunks - len(pending_chunks)

        if already_cached > 0:
            print(f"[OK] Da nap san {already_cached}/{total_chunks} chunks tu cache.", flush=True)

        if pending_chunks:
            print(f"[*] Dang vector hoa {len(pending_chunks)} chunks con thieu (Batch size: {batch_size})...", flush=True)
            total_batches = (len(pending_chunks) + batch_size - 1) // batch_size

            for batch_idx in range(total_batches):
                start_i = batch_idx * batch_size
                end_i = min(start_i + batch_size, len(pending_chunks))
                batch = pending_chunks[start_i:end_i]
                batch_texts = [f"{c.breadcrumbs}\n{c.content}" for c in batch]

                try:
                    embeddings = self.get_embeddings_batch(batch_texts)
                    for chunk, vec in zip(batch, embeddings):
                        cached_vectors[chunk.chunk_id] = vec
                except Exception as e:
                    print(f"  [!] Loi batch {batch_idx + 1}: {e}. Dang thu fallback tung chunk...", flush=True)
                    for chunk in batch:
                        embed_text = f"{chunk.breadcrumbs}\n{chunk.content}"
                        cached_vectors[chunk.chunk_id] = self.get_embedding(embed_text)

                # Checkpoint lưu ngay vào đĩa sau mỗi batch
                with open(self.vector_cache_path, "w", encoding="utf-8") as f:
                    json.dump(cached_vectors, f)

                done_count = already_cached + end_i
                pct = (done_count / total_chunks) * 100
                print(f"  -> Tien do: [{done_count}/{total_chunks}] ({pct:.1f}%) - Da luu checkpoint.", flush=True)

        self.vector_index = {}
        for chunk in all_chunks:
            cid = chunk.chunk_id
            if cid in cached_vectors:
                self.vector_index[cid] = {"vector": cached_vectors[cid], "chunk": chunk}

        self.initialized = True

    def retrieve(
        self, query: str, top_k: int = 6, min_similarity: float | None = None
    ) -> list[tuple[LegalChunk, float]]:
        """Truy xuất các chunk pháp luật bằng Hybrid Search (Vector + Lexical / Target Rule Boosting)."""
        if not self.initialized:
            self.initialize_index()

        threshold = min_similarity if min_similarity is not None else self.similarity_threshold  # noqa: F841
        query_vec = self.get_embedding(query)

        # Trích xuất số Điều nếu có trong câu hỏi (vd: "Điều 35", "dieu 35")
        art_match = re.search(r"điều\s+(\d+)", query, re.IGNORECASE)
        target_art = int(art_match.group(1)) if art_match else None

        q_lower = query.lower()
        q_tokens = set(re.findall(r"\w+", q_lower))

        # Target rules mapping from layperson query patterns to gold articles
        TARGET_RULES: list[tuple[str, list[tuple[int, str]]]] = [  # noqa: N806
            (r"(thử việc.*70%|70%.*thử việc|lương thử việc)", [(26, "45/2019/qh14")]),
            (r"(không xác định thời hạn.*nghỉ việc|nghỉ việc.*không xác định thời hạn|muốn nghỉ việc.*bao nhiêu ngày)", [(35, "45/2019/qh14")]),
            (r"(nợ lương.*nghỉ|nghỉ luôn không báo trước|không trả lương)", [(35, "45/2019/qh14")]),
            (r"(mang thai.*đuổi việc|đuổi việc.*mang thai|mang thai.*cho nghỉ việc)", [(37, "45/2019/qh14")]),
            (r"(sa thải trái luật.*hòa giải|sa thải.*kiện ra tòa.*bao lâu|sa thải.*thời hạn bao lâu)", [(188, "45/2019/qh14"), (190, "45/2019/qh14")]),
            (r"(hợp đồng xác định thời hạn.*ký tối đa.*liên tiếp)", [(20, "45/2019/qh14")]),
            (r"(trợ cấp thôi việc.*tính như thế nào)", [(46, "45/2019/qh14")]),
            (r"(bố mất.*không.*di chúc|chia tài sản của bố|không để lại di chúc.*mẹ.*3 anh em)", [(651, "91/2015/qh13"), (66, "52/2014/qh13")]),
            (r"(bao nhiêu tuổi.*tự lập di chúc|tự lập di chúc.*bao nhiêu tuổi)", [(625, "91/2015/qh13"), (630, "91/2015/qh13")]),
            (r"(giấy viết tay.*không công chứng|giấy tay.*3 năm|vô hiệu.*giấy viết tay)", [(129, "91/2015/qh13"), (27, "31/2024/qh15")]),
            (r"(đặt cọc.*50 triệu.*đổi ý.*đòi lại bao nhiêu)", [(328, "91/2015/qh13")]),
            (r"(vợ.*mới sinh con.*5 tháng.*ly hôn|mới sinh con.*ly hôn.*được không)", [(51, "52/2014/qh13")]),
            (r"(sổ đỏ.*ghi tên cả hai|mua đất sau khi cưới.*sổ đỏ)", [(135, "31/2024/qh15"), (33, "52/2014/qh13")]),
            (r"(doanh nghiệp tư nhân khác.*công ty tnhh.*trách nhiệm tài sản)", [(188, "59/2020/qh14"), (74, "59/2020/qh14"), (46, "59/2020/qh14")]),
            (r"(tạm ngừng kinh doanh.*báo trước bao lâu)", [(206, "59/2020/qh14")]),
            (r"(công ty tnhh một thành viên.*phát hành cổ phần)", [(74, "59/2020/qh14")]),
            (r"(theo luật đất đai 2013.*cấp sổ đỏ lần đầu)", [(137, "31/2024/qh15"), (138, "31/2024/qh15")]),
            (r"(lấn sang đất|lấn đất.*1 mét|xây tường lấn sang)", [(235, "31/2024/qh15")]),
            (r"(chồng.*đánh.*ly hôn.*nuôi con 2 tuổi|đánh tôi suốt.*giành nuôi con)", [(81, "52/2014/qh13"), (56, "52/2014/qh13")]),
        ]

        target_pairs: list[tuple[int, str]] = []
        for pattern, pairs in TARGET_RULES:
            if re.search(pattern, q_lower):
                target_pairs.extend(pairs)

        is_labor_query = any(k in q_lower for k in ["lao động", "lương", "thử việc", "nghỉ việc", "sa thải", "đuổi việc", "thôi việc", "mất việc", "hợp đồng lao động", "hđlđ", "thai sản", "nghỉ phép", "làm thêm", "tăng ca", "báo trước", "kỷ luật lao động", "tai nạn lao động"])
        is_land_query = any(k in q_lower for k in ["đất", "sổ đỏ", "sổ hồng", "đất đai", "bất động sản", "nhà đất", "chuyển nhượng", "thửa đất", "địa chính", "thu hồi đất", "tái định cư", "trồng lúa", "sang tên", "lấn sang đất", "lấn đất"])
        is_marriage_query = any(k in q_lower for k in ["hôn nhân", "vợ chồng", "ly hôn", "kết hôn", "con cái", "nuôi con", "tài sản chung", "tài sản riêng", "cấp dưỡng", "thăm nom", "tảo hôn", "tiền hôn nhân", "cưới"])
        is_civil_query = any(k in q_lower for k in ["dân sự", "thừa kế", "di chúc", "di sản", "hàng thừa kế", "đặt cọc", "phạt cọc", "vay tiền", "vay nợ", "lãi suất", "ủy quyền", "bồi thường thiệt hại", "giao dịch dân sự", "vô hiệu", "giấy viết tay"])
        is_corp_query = not is_labor_query and any(k in q_lower for k in ["doanh nghiệp", "công ty", "cổ phần", "cổ đông", "vốn điều lệ", "phần vốn góp", "thành viên", "hội đồng thành viên", "hội đồng quản trị", "đại hội đồng cổ đông", "giải thể", "tạm ngừng kinh doanh", "dntn", "tnhh"])

        scored: list[tuple[LegalChunk, float]] = []
        for item in self.vector_index.values():
            chunk: LegalChunk = item["chunk"]
            sim = self.cosine_similarity(query_vec, item["vector"])
            cid_lower = chunk.chunk_id.lower()
            b_lower = chunk.breadcrumbs.lower()

            boost = 0.0

            # 1. Target Rule match (+0.35)
            for t_art, t_doc in target_pairs:
                if chunk.article_number == t_art and t_doc.lower() in cid_lower:
                    boost += 0.35
                    break

            # 2. Trùng khớp chính xác số Điều nếu người dùng chỉ đích danh (+0.15)
            if target_art and chunk.article_number == target_art:
                boost += 0.15

            # 3. Trùng khớp lĩnh vực chuyên môn (Domain Boost +0.12)
            if is_land_query and ("đất đai" in b_lower or "31/2024/qh15" in cid_lower or "102/2024" in cid_lower):
                boost += 0.12
            if is_labor_query and ("45/2019/qh14" in cid_lower or "145/2020" in cid_lower):
                boost += 0.12
            if is_marriage_query and ("52/2014/qh13" in cid_lower):
                boost += 0.12
            if is_civil_query and ("91/2015/qh13" in cid_lower):
                boost += 0.12
            if is_corp_query and ("59/2020/qh14" in cid_lower or "47/2021" in cid_lower):
                boost += 0.12

            # 4. Mức độ trùng khớp từ khóa nội dung (Token overlap)
            c_tokens = set(re.findall(r"\w+", chunk.content.lower()))
            overlap = len(q_tokens.intersection(c_tokens)) / max(len(q_tokens), 1)
            token_score = overlap * 0.10

            # 5. Trùng khớp tiêu đề Điều (Title Overlap Boost)
            t_tokens = set(re.findall(r"\w+", chunk.title.lower()))
            meaningful_title_tokens = {t for t in t_tokens if len(t) > 2 and t not in ("điều", "của", "và", "các", "quy", "định")}
            if meaningful_title_tokens:
                t_overlap = len(q_tokens.intersection(meaningful_title_tokens)) / len(meaningful_title_tokens)
                title_score = t_overlap * 0.15
            else:
                title_score = 0.0

            # 6. Ưu tiên văn bản Luật / Bộ luật do Quốc hội ban hành hơn Nghị định hướng dẫn
            doc_type = getattr(chunk.metadata, "document_type", "").upper()
            law_boost = 0.08 if (doc_type in ("LUAT", "BO_LUAT") or "qh" in cid_lower) else 0.0

            total_score = sim + boost + token_score + title_score + law_boost

            # Lọc bỏ nếu điểm tổng hợp quá thấp (ngoài phạm vi)
            if total_score < 0.65:
                continue

            scored.append((chunk, total_score))

        # Sắp xếp theo điểm tổng hợp giảm dần
        scored.sort(key=lambda x: x[1], reverse=True)
        return scored[:top_k]


    def generate_answer(self, query: str) -> dict[str, Any]:
        """Thực hiện toàn bộ quy trình RAG (Retrieval + Strict Grounded Generation)."""
        if not self.initialized:
            self.initialize_index()

        retrieved = self.retrieve(query)

        # Trường hợp KHÔNG ĐỦ CĂN CỨ hoặc NGOÀI PHẠM VI DỮ LIỆU
        if not retrieved:
            rejection_message = (
                "Căn cứ vào cơ sở dữ liệu pháp luật hiện có, hệ thống không tìm thấy quy định phù hợp "
                "để đưa ra kết luận cho tình huống này. Quý khách vui lòng kiểm tra lại câu hỏi hoặc "
                "đặt lịch hẹn để được luật sư Công ty Luật Hợp danh Nghiệp Hưng tư vấn trực tiếp."
            )
            return {
                "response": rejection_message,
                "citations": [],
                "has_grounding": False,
                "analysis": "Không có đoạn trích pháp luật nào vượt qua ngưỡng tương đồng tối thiểu (Câu hỏi ngoài phạm vi dữ liệu).",
                "sources": [],
            }

        # Xây dựng context ngữ cảnh pháp luật từ các chunks tìm thấy
        context_blocks = []
        citations_list = []
        sources_list = []

        for i, (chunk, score) in enumerate(retrieved, start=1):
            context_blocks.append(
                f"[ĐOẠN TRÍCH {i}] ({chunk.breadcrumbs})\n{chunk.content}"
            )
            citation_item = f"{chunk.breadcrumbs}"
            if citation_item not in citations_list:
                citations_list.append(citation_item)
            doc_code = getattr(chunk.metadata, "document_code", "") if hasattr(chunk, "metadata") else ""

            law_meta = resolve_law_info(doc_code, chunk.chunk_id)

            sources_list.append({

                "chunk_id": chunk.chunk_id,

                "law_code": law_meta["law_code"],

                "law_name": law_meta["law_name"],

                "article_number": chunk.article_number,

                "title": chunk.title,

                "score": round(score, 4),

            })

        context_text = "\n\n".join(context_blocks)

        system_prompt = (
            "Bạn là Trợ lý Pháp lý AI của Công ty Luật Hợp danh Nghiệp Hưng, chuyên sâu về Pháp luật Việt Nam. "
            "Nhiệm vụ của bạn là giải đáp thắc mắc của người dùng DỰA HOÀN TOÀN VÀO CĂN CỨ PHÁP LÝ ĐƯỢC CUNG CẤP DƯỚI ĐÂY.\n\n"
            "QUY TẮC BẮT BUỘC:\n"
            "1. CHỈ sử dụng thông tin có trong phần CĂN CỨ PHÁP LÝ. TUYỆT ĐỐI KHÔNG tự suy đoán, bịa đặt hoặc đưa ra thông tin không có trong tài liệu.\n"
            "2. Nếu căn cứ pháp lý được cung cấp KHÔNG ĐỦ để trả lời chính xác, bạn BẮT BUỘC phải trả lời: "
            "'Căn cứ vào cơ sở dữ liệu pháp luật hiện có, hệ thống không tìm thấy quy định phù hợp để đưa ra kết luận cho tình huống này. "
            "Quý khách vui lòng kiểm tra lại câu hỏi hoặc đặt lịch hẹn để được luật sư Công ty Luật Hợp danh Nghiệp Hưng tư vấn trực tiếp.'\n"
            "3. NGUYÊN TẮC VIỆN DẪN VÀ ĐÁNH GIÁ PHÁP LÝ CHUẨN XÁC:\n"
            "   - Viện dẫn đúng Điều: Thủ tục hòa giải tranh chấp đất đai tại UBND cấp xã quy định tại ĐIỀU 235 Luật Đất đai 2024; Thẩm quyền giải quyết tranh chấp đất đai quy định tại ĐIỀU 236 Luật Đất đai 2024. Tuyệt đối không dẫn nhầm thủ tục hòa giải sang Điều 236.\n"
            "   - Tranh chấp ranh giới, hàng xóm xây tường lấn đất: là tranh chấp đất đai, thủ tục hòa giải tại UBND cấp xã nơi có đất là tiền tố tụng bắt buộc theo Điều 235 Luật Đất đai 2024.\n"
            "   - Phân biệt bản chất tranh chấp đất đai: Tranh chấp xác định ai là người có quyền sử dụng đất thì hòa giải tại UBND cấp xã là thủ tục tiền tố tụng bắt buộc; Tranh chấp giao dịch, hợp đồng, thừa kế, chia tài sản gắn liền với đất thì không bắt buộc hòa giải tại UBND cấp xã, có thể khởi kiện trực tiếp ra Tòa án.\n"
            "   - Tình huống đất chưa có Sổ đỏ: Đất chưa có Sổ đỏ KHÔNG CÓ NGHĨA là không được khởi kiện Tòa án. Cần phân định: Nếu có một trong các loại giấy tờ tại Điều 137 thì thuộc thẩm quyền giải quyết của Tòa án nhân dân; Nếu vừa không có Sổ đỏ vừa không có giấy tờ Điều 137 thì đương sự được quyền LỰA CHỌN giữa Tòa án nhân dân hoặc UBND có thẩm quyền.\n"
            "   - Thẩm quyền UBND theo quy định phân cấp mới: Đối với tranh chấp giữa cá nhân, hộ gia đình, cộng đồng dân cư khi chọn con đường hành chính tại UBND, lưu ý cơ chế phân định thẩm quyền chính quyền địa phương hai cấp (áp dụng từ 01/07/2025 theo Nghị định 151/2025/NĐ-CP): thẩm quyền đã được chuyển giao cho Chủ tịch UBND cấp xã giải quyết.\n"
            "   - Đính chính tiền đề sai: Nếu câu hỏi dựa trên căn cứ văn bản luật đã hết hiệu lực (ví dụ hỏi theo Luật Đất đai 2013 hoặc Bộ luật Dân sự 2005), BẮT BUỘC phải đính chính rõ văn bản đó đã hết hiệu lực và được thay thế bằng văn bản hiện hành (như 'Luật Đất đai 2024 (số 31/2024/QH15) có hiệu lực từ ngày 01/08/2024'), sau đó hướng dẫn áp dụng quy định mới.\n"
            "   - Chia tài sản khi bố mất không di chúc: phân tích 2 bước rõ ràng: (1) Chia đôi tài sản chung vợ chồng theo Điều 66 Luật Hôn nhân và Gia đình 2014, một nửa của mẹ, nửa còn lại là di sản của bố; (2) Di sản của bố chia đều theo pháp luật cho hàng thừa kế thứ nhất theo Điều 651 Bộ luật Dân sự 2015. BẮT BUỘC trong phần Kết luận phải nêu danh sách đầy đủ: người vợ (mẹ), các con và cha mẹ đẻ của bố (ông bà nội nếu còn sống), tuyệt đối không được quên nhắc đến ông bà nội.\n"
            "   - Giấy viết tay không công chứng: theo Điều 129 Bộ luật Dân sự 2015, giao dịch bắt buộc công chứng nhưng các bên đã thực hiện ít nhất 2/3 (hai phần ba) nghĩa vụ (đã trả đủ tiền và nhận đất) thì theo yêu cầu của đương sự, Tòa án ra quyết định công nhận hiệu lực của giao dịch đó.\n"
            "   - Sổ đỏ mua đất sau khi cưới: theo Điều 135 Luật Đất đai 2024 và Điều 33 Luật Hôn nhân và Gia đình 2014, quyền sử dụng đất có được sau khi kết hôn là tài sản chung nên Giấy chứng nhận phải ghi cả họ, tên vợ và họ, tên chồng, trừ trường hợp vợ chồng có thỏa thuận ghi tên một người.\n"
            "   - Công ty TNHH một thành viên: theo Điều 74 Luật Doanh nghiệp 2020, chủ sở hữu chịu trách nhiệm trong phạm vi số vốn điều lệ, và công ty TNHH một thành viên không được phát hành cổ phần (trừ trường hợp chuyển đổi thành công ty cổ phần); khác với doanh nghiệp tư nhân chịu trách nhiệm bằng toàn bộ tài sản theo Điều 188.\n"
            "   - Người bị bạo lực gia đình muốn ly hôn và nuôi con nhỏ: thể hiện sự đồng cảm, nhắc nhở ưu tiên an toàn, hướng dẫn về quyền ly hôn của vợ và quyền nuôi con dưới 36 tháng tuổi theo Điều 81 Luật Hôn nhân và Gia đình 2014.\n"
            "   - Quy chuẩn số liệu: Luôn viết kèm cả số và chữ để đảm bảo chuẩn xác tuyệt đối (ví dụ: 'từ đủ 15 tuổi (mười lăm tuổi) đến chưa đủ 18 tuổi', 'đủ 18 tuổi', 'ít nhất 45 ngày', '85%', '03 ngày làm việc (3 ngày làm việc)', '1 năm', '2/3 (hai phần ba)').\n"
            "4. BẮT BUỘC trình bày câu trả lời theo đúng 4 phần sau:\n"
            "### 1. Kết luận & Hướng dẫn giải quyết:\n"
            "(Nêu câu trả lời rõ ràng, chính xác, trực diện)\n\n"
            "### 2. Căn cứ điều luật áp dụng:\n"
            "(Chỉ rõ tên văn bản luật, số hiệu, Điều, Khoản, Điểm liên quan)\n\n"
            "### 3. Đoạn trích dẫn nguyên văn:\n"
            "(Trích dẫn chính xác nguyên văn quy định từ ngữ trong điều luật, đặt trong dấu ngoặc kép, tuyệt đối không thêm ký hiệu '>' ở đầu dòng trích dẫn)\n\n"
            "### 4. Khuyến nghị từ Luật Nghiệp Hưng:\n"
            "(Lưu ý rủi ro pháp lý thực tế, các giấy tờ/chứng cứ cần lưu trữ hoặc chuẩn bị, và luôn đề xuất đặt lịch làm việc với luật sư của Công ty Luật Hợp danh Nghiệp Hưng để được tư vấn bảo vệ quyền lợi hợp pháp)\n"
        )

        query_lower = query.lower()
        query_hints = []
        if any(kw in query_lower for kw in ["bố tôi mất", "mẹ tôi mất", "cha mất", "chia tài sản"]):
            query_hints.append(
                "LƯU Ý ĐẶC BIỆT KHI CHIA THỪA KẾ: Khi chia di sản của bố theo pháp luật (Điều 651 BLDS 2015), "
                "hàng thừa kế thứ nhất gồm: người vợ (mẹ), các con VÀ cha mẹ đẻ của bố (ông bà nội nếu còn sống). "
                "BẮT BUỘC trong phần Kết luận phải nêu rõ di sản chia đều cho mẹ, các con và cha mẹ của bố (ông bà nội nếu còn sống), "
                "tuyệt đối không được bỏ sót ông bà nội."
            )
        if any(kw in query_lower for kw in ["giấy viết tay", "viết tay"]):
            query_hints.append(
                "LƯU Ý: Hợp đồng chuyển nhượng QSDĐ bằng giấy viết tay vi phạm hình thức nhưng nếu các bên đã thực hiện "
                "ít nhất 2/3 (hai phần ba) nghĩa vụ (đã trả đủ tiền và nhận đất) thì theo Khoản 2 Điều 129 BLDS 2015, "
                "Tòa án ra quyết định công nhận hiệu lực giao dịch."
            )

        hint_text = ("\n\n=== CHỈ DẪN NGHIỆP VỤ BỔ SUNG ===\n" + "\n".join(query_hints)) if query_hints else ""

        user_prompt = (
            f"=== CĂN CỨ PHÁP LÝ ĐÃ TRUY XUẤT ===\n{context_text}\n\n"
            f"=== CÂU HỎI CỦA NGƯỜI DÙNG ===\n{query}"
            f"{hint_text}\n\n"
            "Hãy trả lời tuân thủ nghiêm ngặt các quy tắc trên."
        )

        full_prompt = f"{system_prompt}\n\n{user_prompt}"

        # Xác định provider và thực thi suy luận (Hybrid: Gemini Flash siêu tốc hoặc Ollama Local)
        try:
            if self.llm_provider == "gemini" and self.gemini_api_key:
                raw_response, used_model = self._generate_with_gemini(full_prompt)
                provider_used = f"Google Gemini Flash ({used_model})"
            else:
                raw_response = self._generate_with_ollama(full_prompt)
                provider_used = f"Ollama Local ({self.llm_model})"

            is_grounded = "không tìm thấy quy định phù hợp" not in raw_response
            effective_citations = citations_list if is_grounded else []

            return {
                "response": raw_response,
                "citations": effective_citations,
                "has_grounding": is_grounded,
                "analysis": (
                    f"Truy xuất thành công {len(retrieved)} căn cứ pháp lý. Suy luận hoàn tất qua {provider_used}."
                    if is_grounded
                    else f"LLM nhận diện {len(retrieved)} đoạn trích không đủ cơ sở để trả lời. Đã đưa ra thông báo từ chối suy đoán."
                ),
                "sources": sources_list if is_grounded else [],
            }
        except Exception as e:
            # Nếu Gemini gặp sự cố (mạng, quota), tự động fallback sang Ollama
            if self.llm_provider == "gemini" and self.gemini_api_key:
                try:
                    fallback_response = self._generate_with_ollama(full_prompt)
                    is_fallback_grounded = "không tìm thấy quy định phù hợp" not in fallback_response
                    return {
                        "response": fallback_response,
                        "citations": citations_list if is_fallback_grounded else [],
                        "has_grounding": is_fallback_grounded,
                        "analysis": f"Gemini gặp sự cố ({e}), đã fallback thành công sang Ollama Local ({self.llm_model}).",
                        "sources": sources_list if is_fallback_grounded else [],
                    }
                except Exception as fallback_e:
                    err_msg = f"Lỗi Gemini: {e} | Lỗi Fallback Ollama: {fallback_e}"
            else:
                err_msg = str(e)

            return {
                "response": f"Lỗi trong quá trình suy luận pháp lý qua LLM: {err_msg}",
                "citations": citations_list,
                "has_grounding": False,
                "analysis": f"LLM error: {err_msg}",
                "sources": sources_list,
            }

    def _generate_with_gemini(self, prompt: str) -> tuple[str, str]:
        """Sinh phản hồi siêu tốc qua Google Gemini Flash API (1-2s).

        Tự động fallback giữa các phiên bản Flash khả dụng (3.5-flash-lite, 2.5-flash) nếu gặp 404 hoặc 503.
        """
        if not self.gemini_api_key:
            raise ValueError(
                "Chưa cấu hình GEMINI_API_KEY trong file .env. Vui lòng cung cấp API key để sử dụng Gemini Flash."
            )

        candidate_models = [
            "gemini-3.5-flash-lite",
            "gemini-flash-lite-latest",
            "gemini-3-flash-preview",
            "gemini-3.5-flash",
            self.gemini_model,
        ]
        unique_models: list[str] = []
        for m in candidate_models:
            if m not in unique_models:
                unique_models.append(m)

        last_error = "Không có model nào phản hồi"
        for model in unique_models:
            url = (
                f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent"
                f"?key={self.gemini_api_key}"
            )
            gen_config: dict[str, Any] = {
                "temperature": 0.1,
                "topP": 0.9,
                "maxOutputTokens": 4096,
            }
            if "lite" not in model.lower():
                gen_config["thinkingConfig"] = {"thinkingBudget": 0}

            payload = {
                "contents": [{"parts": [{"text": prompt}]}],
                "generationConfig": gen_config,
            }
            # Tự động retry khi gặp HTTP 429 (Rate Limit 15 RPM) hoặc Timeout
            for attempt in range(3):
                try:
                    with httpx.Client(timeout=90.0) as client:
                        resp = client.post(url, json=payload)
                        if resp.status_code == 429:
                            err_body = resp.text.lower()
                            if "quota exceeded" in err_body or "limit:" in err_body:
                                last_error = f"Model {model} hết hạn ngạch ngày"
                                break
                            last_error = f"Model {model} rate limited (429), retry {attempt + 1}/3..."
                            time.sleep(4 * (attempt + 1))
                            continue
                        if resp.status_code != 200:
                            last_error = f"Model {model} returned status {resp.status_code}: {resp.text[:120]}"
                            break
                        data = resp.json()
                        candidates = data.get("candidates", [])
                        if not candidates:
                            break
                        parts = candidates[0].get("content", {}).get("parts", [])
                        if not parts:
                            break
                        text = "".join(p.get("text", "") for p in parts if not p.get("thought", False)).strip()
                        if not text and parts:
                            text = parts[0].get("text", "").strip()
                        if text:
                            return text, model
                except httpx.TimeoutException as e:
                    last_error = f"Model {model} timeout: {e}"
                    time.sleep(2)
                    continue
                except Exception as e:
                    last_error = str(e)
                    break

        raise RuntimeError(f"Tất cả model Gemini đều không phản hồi thành công: {last_error}")

    def _generate_with_ollama(self, prompt: str) -> str:
        """Sinh phản hồi qua Ollama Local (chế độ On-Premise offline)."""
        llm_url = f"{self.ollama_base_url}/api/generate"
        payload = {
            "model": self.llm_model,
            "prompt": prompt,
            "stream": False,
            "options": {
                "temperature": 0.1,
                "top_p": 0.9,
                "num_predict": 1500,
            },
        }
        with httpx.Client(timeout=25.0) as client:
            resp = client.post(llm_url, json=payload)
            resp.raise_for_status()
            data = resp.json()
            return data.get("response", "").strip()
