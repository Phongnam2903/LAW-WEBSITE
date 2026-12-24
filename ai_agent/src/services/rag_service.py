import json
import logging
import re
import threading
import time
from collections.abc import Callable, Iterator
from pathlib import Path
from typing import Any

import httpx
import numpy as np

from src.config import get_settings
from src.models.legal_document import LegalChunk
from src.models.legal_mappings import find_superseded_laws, resolve_law_info
from src.services.legal_corpus_service import LegalCorpusService

logger = logging.getLogger(__name__)

GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/models"
# Model hết hạn ngạch ngày hoặc không tồn tại: bỏ qua một lúc thay vì thử lại ở mọi câu hỏi
MODEL_COOLDOWN_SECONDS = 600
STOP_WORDS = ("điều", "của", "và", "các", "quy", "định")


def _tokens(text: str) -> set[str]:
    return set(re.findall(r"\w+", text.lower()))


class ModelUnavailableError(Exception):
    """Một model Gemini không trả lời được; `busy` nghĩa là chờ vài giây rồi thử lại thì có thể được."""

    def __init__(self, message: str, busy: bool = False):
        super().__init__(message)
        self.busy = busy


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
        similarity_threshold: float | None = None,
        data_root: Path | None = None,
    ):
        settings = get_settings()
        self.llm_provider = llm_provider or settings.llm_provider
        self.gemini_api_key = gemini_api_key if gemini_api_key is not None else settings.gemini_api_key
        self.gemini_model = gemini_model or settings.gemini_model

        # Windows thử IPv6 trước cho "localhost" và chờ khoảng 2 giây mới chuyển sang IPv4, nơi Ollama lắng nghe
        self.ollama_base_url = (ollama_base_url or settings.ollama_base_url).replace("://localhost", "://127.0.0.1")
        self.embed_model = embed_model or settings.ollama_embed_model
        self.llm_model = llm_model or settings.ollama_model
        self.similarity_threshold = (
            similarity_threshold if similarity_threshold is not None else settings.similarity_threshold
        )

        self.corpus_service = LegalCorpusService(data_root=data_root)
        self.cache_dir = self.corpus_service.data_root / "cache"
        self.cache_dir.mkdir(parents=True, exist_ok=True)
        # Mỗi mô hình embedding một file cache: vector của hai mô hình không so sánh được với nhau
        model_slug = re.sub(r"[^a-z0-9._-]+", "_", self.embed_model.lower())
        self.vector_cache_path = self.cache_dir / f"vector_index_cache_{model_slug}.json"

        # Dòng i của ma trận là vector đã chuẩn hóa của chunk i; từ của nội dung và tiêu đề được tách sẵn
        self.chunks: list[LegalChunk] = []
        self.matrix = np.empty((0, 0), dtype=np.float32)
        self.chunk_tokens: list[tuple[set[str], set[str]]] = []
        self._http = httpx.Client(timeout=60.0)
        self._cooldown: dict[str, float] = {}
        self.initialized = False
        self._init_lock = threading.Lock()

    def get_embedding(self, text: str) -> list[float]:
        """Tạo vector embedding cho văn bản qua Ollama API (hỗ trợ tự động truncate tránh tràn context)."""
        # Thử endpoint hiện đại /api/embed trước (hỗ trợ tự truncate nếu vượt context 2048)
        embed_url = f"{self.ollama_base_url}/api/embed"
        try:
            resp = self._http.post(embed_url, json={"model": self.embed_model, "input": text, "truncate": True})
            if resp.status_code == 200:
                embeddings = resp.json().get("embeddings", [])
                if embeddings:
                    return embeddings[0]
        except Exception:
            pass

        # Fallback về /api/embeddings cũ
        url = f"{self.ollama_base_url}/api/embeddings"
        safe_text = text[:6000] if len(text) > 6000 else text
        payload = {"model": self.embed_model, "prompt": safe_text}
        try:
            resp = self._http.post(url, json=payload)
            resp.raise_for_status()
            return resp.json()["embedding"]
        except Exception as e:
            raise RuntimeError(f"Lỗi khi gọi embedding từ Ollama ({self.embed_model}): {e}")

    def get_embeddings_batch(self, texts: list[str]) -> list[list[float]]:
        """Tạo vector embeddings cho một danh sách văn bản theo batch qua Ollama API."""
        embed_url = f"{self.ollama_base_url}/api/embed"
        try:
            resp = self._http.post(
                embed_url, json={"model": self.embed_model, "input": texts, "truncate": True}, timeout=120.0
            )
            if resp.status_code == 200:
                embeddings = resp.json().get("embeddings", [])
                if len(embeddings) == len(texts):
                    return embeddings
        except Exception:
            pass

        # Fallback tuần tự từng text nếu batch thất bại
        return [self.get_embedding(t) for t in texts]

    @staticmethod
    def _normalize(vectors: np.ndarray) -> np.ndarray:
        """Đưa mỗi dòng về độ dài 1, để tích vô hướng chính là cosine. Vector 0 giữ nguyên."""
        norms = np.linalg.norm(vectors, axis=1, keepdims=True)
        return vectors / np.where(norms == 0, 1, norms)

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

        # Bỏ vector của các chunk không còn trong corpus
        valid_ids = {c.chunk_id for c in all_chunks}
        orphan_ids = cached_vectors.keys() - valid_ids
        if orphan_ids:
            for cid in orphan_ids:
                del cached_vectors[cid]
            with open(self.vector_cache_path, "w", encoding="utf-8") as f:
                json.dump(cached_vectors, f)
            print(f"[OK] Da xoa {len(orphan_ids)} vector khong con trong corpus.", flush=True)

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

        # Hai file có thể cùng chứa một chunk_id: giữ bản sau
        self.chunks = list({c.chunk_id: c for c in all_chunks if c.chunk_id in cached_vectors}.values())
        self.matrix = self._normalize(np.array([cached_vectors[c.chunk_id] for c in self.chunks], dtype=np.float32))
        self.chunk_tokens = [
            (_tokens(c.content), {t for t in _tokens(c.title) if len(t) > 2 and t not in STOP_WORDS})
            for c in self.chunks
        ]

        self.initialized = True

    def _ensure_index(self) -> None:
        """Nạp index một lần, kể cả khi nhiều request đầu tiên đến cùng lúc."""
        with self._init_lock:
            if not self.initialized:
                self.initialize_index()

    def retrieve(
        self, query: str, top_k: int = 6, min_similarity: float | None = None
    ) -> list[tuple[LegalChunk, float]]:
        """Truy xuất các chunk pháp luật bằng Hybrid Search (Vector + Lexical Boosting)."""
        self._ensure_index()

        threshold = min_similarity if min_similarity is not None else self.similarity_threshold
        query_vec = self._normalize(np.array([self.get_embedding(query)], dtype=np.float32))[0]

        # Trích xuất số Điều nếu có trong câu hỏi (vd: "Điều 35", "dieu 35")
        art_match = re.search(r"điều\s+(\d+)", query, re.IGNORECASE)
        target_art = int(art_match.group(1)) if art_match else None

        q_lower = query.lower()
        q_tokens = _tokens(query)

        is_labor_query = any(k in q_lower for k in ["lao động", "lương", "thử việc", "nghỉ việc", "sa thải", "đuổi việc", "thôi việc", "mất việc", "hợp đồng lao động", "hđlđ", "thai sản", "nghỉ phép", "làm thêm", "tăng ca", "báo trước", "kỷ luật lao động", "tai nạn lao động"])
        is_land_query = any(k in q_lower for k in ["đất", "sổ đỏ", "sổ hồng", "đất đai", "bất động sản", "nhà đất", "chuyển nhượng", "thửa đất", "địa chính", "thu hồi đất", "tái định cư", "trồng lúa", "sang tên", "lấn sang đất", "lấn đất"])
        is_marriage_query = any(k in q_lower for k in ["hôn nhân", "vợ chồng", "ly hôn", "kết hôn", "con cái", "nuôi con", "tài sản chung", "tài sản riêng", "cấp dưỡng", "thăm nom", "tảo hôn", "tiền hôn nhân", "cưới"])
        is_civil_query = any(k in q_lower for k in ["dân sự", "thừa kế", "di chúc", "di sản", "hàng thừa kế", "đặt cọc", "phạt cọc", "vay tiền", "vay nợ", "lãi suất", "ủy quyền", "bồi thường thiệt hại", "giao dịch dân sự", "vô hiệu", "giấy viết tay"])
        is_corp_query = not is_labor_query and any(k in q_lower for k in ["doanh nghiệp", "công ty", "cổ phần", "cổ đông", "vốn điều lệ", "phần vốn góp", "thành viên", "hội đồng thành viên", "hội đồng quản trị", "đại hội đồng cổ đông", "giải thể", "tạm ngừng kinh doanh", "dntn", "tnhh"])

        scored: list[tuple[LegalChunk, float]] = []
        for chunk, sim, (c_tokens, title_tokens) in zip(
            self.chunks, (self.matrix @ query_vec).tolist(), self.chunk_tokens
        ):
            # Lọc theo cosine gốc: tổng điểm đã cộng boost nên không dùng làm ngưỡng được
            if sim < threshold:
                continue
            cid_lower = chunk.chunk_id.lower()
            b_lower = chunk.breadcrumbs.lower()

            boost = 0.0

            # 1. Trùng khớp chính xác số Điều nếu người dùng chỉ đích danh (+0.15)
            if target_art and chunk.article_number == target_art:
                boost += 0.15

            # 2. Trùng khớp lĩnh vực chuyên môn (Domain Boost +0.12)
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

            # 3. Mức độ trùng khớp từ khóa nội dung (Token overlap)
            overlap = len(q_tokens.intersection(c_tokens)) / max(len(q_tokens), 1)
            token_score = overlap * 0.10

            # 4. Trùng khớp tiêu đề Điều (Title Overlap Boost)
            title_score = len(q_tokens & title_tokens) / len(title_tokens) * 0.15 if title_tokens else 0.0

            # 5. Ưu tiên văn bản Luật / Bộ luật do Quốc hội ban hành hơn Nghị định hướng dẫn
            doc_type = getattr(chunk.metadata, "document_type", "").upper()
            law_boost = 0.08 if (doc_type in ("LUAT", "BO_LUAT") or "qh" in cid_lower) else 0.0

            total_score = sim + boost + token_score + title_score + law_boost

            scored.append((chunk, total_score))

        # Sắp xếp theo điểm tổng hợp giảm dần
        scored.sort(key=lambda x: x[1], reverse=True)
        return scored[:top_k]

    def generate_answer(
        self,
        query: str,
        retrieved: list[tuple[LegalChunk, float]] | None = None,
        on_text: Callable[[str], None] | None = None,
    ) -> dict[str, Any]:
        """Thực hiện toàn bộ quy trình RAG (Retrieval + Strict Grounded Generation).

        `retrieved` là căn cứ đã tra cứu sẵn. `on_text` nhận từng đoạn văn bản ngay khi mô hình viết ra.
        """
        if retrieved is None:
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
            law_meta = resolve_law_info(chunk.metadata.document_code, chunk.chunk_id)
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
            "   - Đính chính tiền đề sai: Nếu câu hỏi dựa trên tiền đề sai (viện dẫn văn bản đã hết hiệu lực, Điều luật không tồn tại, "
            "con số hoặc điều kiện không đúng với căn cứ pháp lý), BẮT BUỘC phải chỉ ra điểm sai trước, sau đó trả lời theo quy định đúng. "
            "Thông tin văn bản hết hiệu lực và văn bản thay thế chỉ lấy từ phần THÔNG TIN HIỆU LỰC VĂN BẢN (nếu có).\n"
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

        superseded = find_superseded_laws(query)
        validity_text = (
            "\n\n=== THÔNG TIN HIỆU LỰC VĂN BẢN ===\n"
            + "\n".join(
                f"- {law['old_name']} ({law['old_code']}) đã hết hiệu lực, được thay thế bởi "
                f"{law['new_name']} (số {law['new_code']}) có hiệu lực từ ngày {law['effective_date']}."
                for law in superseded
            )
            if superseded
            else ""
        )

        user_prompt = (
            f"=== CĂN CỨ PHÁP LÝ ĐÃ TRUY XUẤT ===\n{context_text}\n\n"
            f"=== CÂU HỎI CỦA NGƯỜI DÙNG ===\n{query}"
            f"{validity_text}\n\n"
            "Hãy trả lời tuân thủ nghiêm ngặt các quy tắc trên."
        )

        full_prompt = f"{system_prompt}\n\n{user_prompt}"

        raw_response, provider_used = self.generate(full_prompt, on_text)
        is_grounded = "không tìm thấy quy định phù hợp" not in raw_response
        return {
            "response": raw_response,
            "citations": citations_list if is_grounded else [],
            "has_grounding": is_grounded,
            "analysis": (
                f"Truy xuất thành công {len(retrieved)} căn cứ pháp lý. Suy luận hoàn tất qua {provider_used}."
                if is_grounded
                else f"LLM nhận diện {len(retrieved)} đoạn trích không đủ cơ sở để trả lời. Đã đưa ra thông báo từ chối suy đoán."
            ),
            # sources = kết quả retrieval, luôn trả về để đo retrieval độc lập với việc LLM từ chối
            "sources": sources_list,
        }

    def generate(self, prompt: str, on_text: Callable[[str], None] | None = None) -> tuple[str, str]:
        """Gọi LLM, trả về (văn bản, tên provider). Gemini lỗi thì chuyển sang Ollama; cả hai lỗi thì raise."""
        started = False

        def collect(pieces: Iterator[str]) -> str:
            nonlocal started
            text = ""
            for piece in pieces:
                started = True
                text += piece
                if on_text:
                    on_text(piece)
            return text.strip()

        if self.llm_provider == "gemini" and self.gemini_api_key:
            try:
                text, model = self._generate_with_gemini(prompt, collect)
                return text, f"Google Gemini Flash ({model})"
            except Exception as e:
                # Khách đã đọc được một phần: nối bằng câu trả lời của mô hình khác sẽ thành văn bản lộn xộn
                if started and on_text:
                    raise
                logger.warning("Gemini lỗi, chuyển sang Ollama: %s", e)
        text = collect(self._stream_ollama(prompt))
        if not text:
            raise RuntimeError("Ollama trả về câu trả lời rỗng")
        return text, f"Ollama Local ({self.llm_model})"

    def _generate_with_gemini(self, prompt: str, collect: Callable[[Iterator[str]], str]) -> tuple[str, str]:
        """Thử lần lượt các model Flash; nếu tất cả đều đang quá tải thì chờ một lượt rồi thử lại."""
        models = list(dict.fromkeys([
            "gemini-3.5-flash-lite",
            "gemini-flash-lite-latest",
            "gemini-3-flash-preview",
            "gemini-3.5-flash",
            self.gemini_model,
        ]))
        error = ModelUnavailableError("mọi model đều đang tạm nghỉ")
        for wait in (0, 5):
            time.sleep(wait)
            for model in models:
                if self._cooldown.get(model, 0) > time.monotonic():
                    continue
                try:
                    return collect(self._stream_gemini(model, prompt)), model
                except ModelUnavailableError as e:
                    error = e
                    if not e.busy:
                        self._cooldown[model] = time.monotonic() + MODEL_COOLDOWN_SECONDS
            if not error.busy:
                break
        raise error

    def _stream_gemini(self, model: str, prompt: str) -> Iterator[str]:
        config: dict[str, Any] = {"temperature": 0.1, "topP": 0.9, "maxOutputTokens": 4096}
        if "lite" not in model.lower():
            config["thinkingConfig"] = {"thinkingBudget": 0}
        started = False
        try:
            with self._http.stream(
                "POST",
                f"{GEMINI_URL}/{model}:streamGenerateContent?alt=sse",
                json={"contents": [{"parts": [{"text": prompt}]}], "generationConfig": config},
                # Đặt key trong header: URL bị ghi vào log
                headers={"x-goog-api-key": self.gemini_api_key},
                timeout=httpx.Timeout(30.0, connect=5.0),
            ) as resp:
                if resp.status_code != 200:
                    body = resp.read().decode(errors="replace")
                    daily_quota = resp.status_code == 429 and "perday" in body.lower()
                    raise ModelUnavailableError(
                        f"{model}: HTTP {resp.status_code} {body[:120]}",
                        busy=resp.status_code in (429, 500, 503) and not daily_quota,
                    )
                for line in resp.iter_lines():
                    if not line.startswith("data:"):
                        continue
                    for candidate in json.loads(line[5:]).get("candidates", [])[:1]:
                        for part in candidate.get("content", {}).get("parts", []):
                            if part.get("text") and not part.get("thought"):
                                started = True
                                yield part["text"]
        except httpx.HTTPError as e:
            if started:
                raise
            raise ModelUnavailableError(f"{model}: {type(e).__name__}", busy=True) from e
        if not started:
            raise ModelUnavailableError(f"{model}: câu trả lời rỗng", busy=True)

    def _stream_ollama(self, prompt: str) -> Iterator[str]:
        """Sinh phản hồi qua Ollama Local (chế độ On-Premise offline)."""
        payload = {
            "model": self.llm_model,
            "prompt": prompt,
            "stream": True,
            "options": {"temperature": 0.1, "top_p": 0.9, "num_predict": 1500},
        }
        # Giới hạn này tính giữa hai đoạn văn bản, không phải cho cả câu trả lời
        with self._http.stream("POST", f"{self.ollama_base_url}/api/generate", json=payload, timeout=25.0) as resp:
            resp.raise_for_status()
            for line in resp.iter_lines():
                piece = json.loads(line).get("response", "") if line else ""
                if piece:
                    yield piece
