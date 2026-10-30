from src.models.legal_mappings import find_superseded_laws, resolve_law_info


def test_exact_law_code():
    assert resolve_law_info("45/2019/QH14")["law_code"] == "BLLD2019"


def test_decree_code_with_vietnamese_d():
    assert resolve_law_info("102/2024/NĐ-CP")["law_code"] == "ND102_2024"


def test_empty_code_is_unknown():
    # Mã rỗng trước đây khớp nhầm với mọi khóa và bị gán thành BLLD2019
    assert resolve_law_info("")["law_code"] == "UNKNOWN"


def test_partial_code_is_unknown():
    assert resolve_law_info("2/2022")["law_code"] == "UNKNOWN"


def test_fallback_to_chunk_id():
    info = resolve_law_info("", "VN:LUAT:52/2014/QH13:CHUNK_ART_33")
    assert info["law_code"] == "HNGD2014"


def test_unregistered_code_is_unknown():
    info = resolve_law_info("99/2099/QH99")
    assert info == {"law_code": "UNKNOWN", "law_name": "99/2099/QH99"}


def test_superseded_law_found_with_nam_before_year():
    laws = find_superseded_laws("Theo Luật Đất đai năm 2013 thì cấp sổ đỏ thế nào?")
    assert [law["new_code"] for law in laws] == ["31/2024/QH15"]


def test_superseded_law_found_by_document_code():
    laws = find_superseded_laws("Điều 3 của 33/2005/QH11 quy định gì?")
    assert [law["new_code"] for law in laws] == ["91/2015/QH13"]


def test_current_law_is_not_superseded():
    assert find_superseded_laws("Luật Đất đai 2024 quy định gì về sổ đỏ?") == []
