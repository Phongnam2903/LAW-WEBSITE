from src.models.legal_mappings import resolve_law_info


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
