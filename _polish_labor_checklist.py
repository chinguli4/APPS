from __future__ import annotations

import datetime as dt
import os
import re
import zipfile
from copy import deepcopy
from pathlib import Path

from lxml import etree


DOCX = Path(r"D:\apps\667bd30141c419b626102086_근로감독 체크리스트 양식_정돈본.docx")
TMP = DOCX.with_name(DOCX.stem + ".__tmp__.docx")

W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
PKG_REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
XML_NS = "http://www.w3.org/XML/1998/namespace"
NS = {"w": W_NS, "r": R_NS, "pr": PKG_REL_NS}


def w(tag: str) -> str:
    return f"{{{W_NS}}}{tag}"


def _xml_bytes(root: etree._Element) -> bytes:
    return etree.tostring(root, xml_declaration=True, encoding="UTF-8", standalone="yes")


def _paragraph_text(p: etree._Element) -> str:
    return "".join(p.xpath(".//w:t/text() | .//w:delText/text()", namespaces=NS))


def _first_run_props(p: etree._Element) -> etree._Element | None:
    rpr = p.find(".//w:rPr", namespaces=NS)
    return deepcopy(rpr) if rpr is not None else None


def _set_paragraph_text(
    p: etree._Element, text: str, rpr_template: etree._Element | None = None
) -> None:
    if rpr_template is None:
        rpr_template = _first_run_props(p)

    for child in list(p):
        if child.tag != w("pPr"):
            p.remove(child)

    run = etree.SubElement(p, w("r"))
    if rpr_template is not None:
        run.append(deepcopy(rpr_template))
    t = etree.SubElement(run, w("t"))
    if text.startswith(" ") or text.endswith(" "):
        t.set(f"{{{XML_NS}}}space", "preserve")
    t.text = text


def _new_paragraph_like(p: etree._Element) -> etree._Element:
    new_p = etree.Element(w("p"))
    ppr = p.find("w:pPr", namespaces=NS)
    if ppr is not None:
        new_p.append(deepcopy(ppr))
    return new_p


def _set_cell_lines(tc: etree._Element, lines: list[str]) -> None:
    paras = tc.xpath("./w:p", namespaces=NS)
    if not paras:
        paras = [etree.SubElement(tc, w("p"))]

    base_p = paras[-1]
    base_rpr = _first_run_props(paras[0])
    while len(paras) < len(lines):
        new_p = _new_paragraph_like(base_p)
        tc.append(new_p)
        paras.append(new_p)

    for p, text in zip(paras, lines):
        _set_paragraph_text(p, text, base_rpr)

    for p in paras[len(lines) :]:
        tc.remove(p)


def _ensure_content_types(ct_root: etree._Element) -> None:
    xpath = "//*[local-name()='Override' and @PartName='/word/comments.xml']"
    if ct_root.xpath(xpath):
        return
    content_type_ns = ct_root.nsmap.get(None)
    override_tag = f"{{{content_type_ns}}}Override" if content_type_ns else "Override"
    override = etree.Element(override_tag)
    override.set("PartName", "/word/comments.xml")
    override.set(
        "ContentType",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.comments+xml",
    )
    ct_root.append(override)


def _ensure_document_rels(rels_root: etree._Element) -> None:
    rel_type = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/comments"
    for rel in rels_root.xpath("//pr:Relationship", namespaces=NS):
        if rel.get("Type") == rel_type and rel.get("Target") == "comments.xml":
            return

    ids: list[int] = []
    for rel in rels_root.xpath("//pr:Relationship", namespaces=NS):
        match = re.fullmatch(r"rId(\d+)", rel.get("Id", ""))
        if match:
            ids.append(int(match.group(1)))

    rel = etree.SubElement(rels_root, f"{{{PKG_REL_NS}}}Relationship")
    rel.set("Id", f"rId{max(ids) + 1 if ids else 1}")
    rel.set("Type", rel_type)
    rel.set("Target", "comments.xml")


def _comments_root(existing: bytes | None) -> etree._Element:
    if existing is not None:
        return etree.fromstring(existing)
    return etree.Element(w("comments"), nsmap={"w": W_NS})


def _next_comment_id(comments_root: etree._Element) -> int:
    ids: list[int] = []
    for comment in comments_root.xpath("//w:comment", namespaces=NS):
        value = comment.get(w("id"))
        if value is not None and value.isdigit():
            ids.append(int(value))
    return max(ids) + 1 if ids else 0


def _add_comment_anchor(p: etree._Element, comment_id: int) -> None:
    start = etree.Element(w("commentRangeStart"))
    start.set(w("id"), str(comment_id))
    insert_at = 1 if len(p) and p[0].tag == w("pPr") else 0
    p.insert(insert_at, start)

    end = etree.Element(w("commentRangeEnd"))
    end.set(w("id"), str(comment_id))
    p.append(end)

    run = etree.SubElement(p, w("r"))
    rpr = etree.SubElement(run, w("rPr"))
    rstyle = etree.SubElement(rpr, w("rStyle"))
    rstyle.set(w("val"), "CommentReference")
    ref = etree.SubElement(run, w("commentReference"))
    ref.set(w("id"), str(comment_id))


def _append_comment(
    comments_root: etree._Element, comment_id: int, text: str, author: str
) -> None:
    comment = etree.SubElement(comments_root, w("comment"))
    comment.set(w("id"), str(comment_id))
    comment.set(w("author"), author)
    comment.set(w("date"), dt.datetime.utcnow().replace(microsecond=0).isoformat() + "Z")

    p = etree.SubElement(comment, w("p"))
    run = etree.SubElement(p, w("r"))
    t = etree.SubElement(run, w("t"))
    t.text = text


def _add_review_comments(
    doc_root: etree._Element, comments_root: etree._Element, adds: list[tuple[str, str]]
) -> None:
    next_id = _next_comment_id(comments_root)
    missing: list[str] = []

    for needle, comment_text in adds:
        hit = None
        for p in doc_root.xpath(".//w:p", namespaces=NS):
            if needle in _paragraph_text(p):
                hit = p
                break
        if hit is None:
            missing.append(needle)
            continue

        _add_comment_anchor(hit, next_id)
        _append_comment(comments_root, next_id, comment_text, author="Codex Review")
        next_id += 1

    if missing:
        raise RuntimeError(f"Could not place review comments for: {missing}")


def main() -> None:
    with zipfile.ZipFile(DOCX, "r") as zin:
        doc_root = etree.fromstring(zin.read("word/document.xml"))
        tables = doc_root.xpath(".//w:tbl", namespaces=NS)
        if len(tables) < 2:
            raise RuntimeError("Expected two tables in the checklist document.")

        body_paras = doc_root.xpath("./w:body/w:p", namespaces=NS)
        if body_paras:
            _set_paragraph_text(body_paras[0], "근로감독 대비 자가 점검 체크리스트")

        rows = tables[0].xpath("./w:tr", namespaces=NS)
        _set_cell_lines(rows[0].xpath("./w:tc", namespaces=NS)[1], ["점검 항목"])

        checklist_edits: dict[int, list[str]] = {
            2: ["근로계약서를 서면(전자문서 포함)으로 작성·교부했는지"],
            3: [
                "근로계약서에 필수 기재사항을 명시했는지",
                "(임금, 소정근로시간, 휴일, 연차유급휴가, 근무지, 담당업무, 취업규칙에서 정한 사항)",
            ],
            4: ["근로자의 사망 또는 퇴직 시 임금·보상금 등 금품을 기한 내(14일 이내) 지급했는지"],
            5: ["해고예고를 하고 해고 사유 등을 서면으로 통지했는지"],
            6: ["근로계약 관련 서류를 보존기간(3년) 동안 보관했는지"],
            7: ["임금 지급 원칙(매월 1회 이상, 통화로 직접 지급)을 준수했는지"],
            8: ["임금명세서를 교부했는지"],
            9: ["법정근로시간 및 연장근로 한도를 준수했는지(5인 미만 사업장 적용 제외)"],
            10: ["연장근로를 실시한 경우 근로자와 합의했는지(5인 미만 사업장 적용 제외)"],
            11: ["휴게시간을 부여하고 자유로운 이용을 보장했는지"],
            12: ["주휴일과 주휴수당을 보장했는지"],
            13: ["관공서 공휴일 및 대체공휴일을 유급휴일로 보장했는지(5인 미만 사업장 적용 제외)"],
            14: ["시간외근로수당을 지급했는지(5인 미만 사업장은 가산수당 적용 제외)"],
            15: ["연차유급휴가를 부여하고 미사용 연차수당을 지급했는지(5인 미만 사업장 적용 제외)"],
            16: ["취업규칙을 작성·신고하고, 근로자 의견 청취·동의 절차를 거쳤는지(10인 미만 사업장 적용 제외)"],
            17: [
                "취업규칙에 필수 기재사항을 명시했는지(10인 미만 사업장 적용 제외)",
                "(시업·종업시간, 휴게·휴일·휴가, 임금, 퇴직급여, 모성보호, 안전보건, 직장 내 괴롭힘 예방조치 등)",
            ],
            18: ["출산전후휴가를 보장했는지"],
            19: ["노사협의회를 설치·운영했는지"],
            20: ["최저임금을 준수하고 근로자에게 주지했는지"],
            21: ["퇴직급여제도(퇴직연금제도 등)를 설정·운영하고 이행했는지"],
            22: ["퇴직금을 지급기한(14일 이내) 내에 지급했는지"],
            23: ["기간제·단시간근로자의 근로계약서를 서면(전자문서 포함)으로 작성·교부했는지"],
            24: [
                "기간제·단시간근로자 근로계약서에 필수 기재사항을 명시했는지",
                "(근로계약기간, 근로시간·휴게, 임금, 휴일·휴가, 근무지, 종사업무, 근로일별 근로시간)",
            ],
            25: ["기간제·단시간근로자에 대한 차별 금지 의무를 준수했는지"],
            26: ["직장 내 성희롱 예방교육을 실시했는지(10인 미만 사업장은 교육자료 게시·배포 가능)"],
            27: ["육아휴직을 보장하고 불리한 처우를 금지했는지"],
            28: ["파견근로자에 대한 차별 금지 의무를 준수했는지"],
        }

        for row_idx, lines in checklist_edits.items():
            target_cell = rows[row_idx].xpath("./w:tc", namespaces=NS)[1]
            _set_cell_lines(target_cell, lines)

        notice_cell = tables[1].xpath("./w:tr/w:tc", namespaces=NS)[0]
        _set_cell_lines(
            notice_cell,
            [
                "안내사항",
                "- 본 양식의 각 조항 및 안내 문구는 사업장 상황에 따라 수정·보완·삭제·변경될 수 있으며, 법적 효력 또는 표준 양식으로서의 효력을 가지지 않습니다.",
                "- 본 양식을 그대로 사용하여 발생하는 분쟁이나 기타 손해에 대해 샤플앤컴퍼니는 법적 책임을 지지 않습니다.",
            ],
        )

        comments_bytes = zin.read("word/comments.xml") if "word/comments.xml" in zin.namelist() else None
        comments_root = _comments_root(comments_bytes)

        review_comments = [
            (
                "근로자의 사망 또는 퇴직 시",
                "검토 필요: 14일 지급기한과 지급기일 연장 가능 조건은 최신 법령 및 해당 사실관계에 따라 확인하세요.",
            ),
            (
                "법정근로시간 및 연장근로 한도",
                "검토 필요: 5인 미만 사업장 관련 적용 제외 범위와 상시 근로자 수 산정 기준은 항목별로 확인하세요.",
            ),
            (
                "연장근로를 실시한 경우",
                "검토 필요: 연장근로 합의 의무의 적용 범위와 5인 미만 사업장 예외를 최신 기준으로 확인하세요.",
            ),
            (
                "관공서 공휴일 및 대체공휴일",
                "검토 필요: 공휴일·대체공휴일 유급 보장의 적용 사업장 범위와 예외를 확인하세요.",
            ),
            (
                "시간외근로수당을 지급했는지",
                "검토 필요: 5인 미만 사업장에서 제외되는 가산수당 범위와 기본 임금 지급 의무를 구분해 확인하세요.",
            ),
            (
                "연차유급휴가를 부여하고",
                "검토 필요: 연차유급휴가 및 미사용수당은 상시 근로자 수와 산정기간에 따라 적용 여부가 달라질 수 있습니다.",
            ),
            (
                "취업규칙을 작성·신고하고",
                "검토 필요: 취업규칙 작성·신고 의무의 인원 기준과 변경 시 의견 청취·동의 요건을 확인하세요.",
            ),
            (
                "취업규칙에 필수 기재사항",
                "검토 필요: 필수 기재사항 목록은 최신 근로기준법 제93조 및 사업장 운영 항목에 맞춰 확인하세요.",
            ),
            (
                "노사협의회를 설치·운영",
                "검토 필요: 노사협의회 의무는 별도 법령상 대상 사업장 요건이 있으므로 상시 근로자 수와 설치 단위를 확인하세요.",
            ),
            (
                "퇴직금을 지급기한",
                "검토 필요: 퇴직급여 지급기한 및 당사자 합의에 따른 연장 가능 여부를 최신 기준으로 확인하세요.",
            ),
            (
                "직장 내 성희롱 예방교육",
                "검토 필요: 10인 미만 사업장 또는 단일 성별 사업장에 대한 교육자료 게시·배포 방식의 인정 요건을 확인하세요.",
            ),
            (
                "샤플앤컴퍼니는 법적 책임",
                "검토 필요: 면책 문구의 효력은 계약관계, 표시 방식, 관련 법령에 따라 달라질 수 있으므로 법무 검토가 필요합니다.",
            ),
        ]
        _add_review_comments(doc_root, comments_root, review_comments)

        ct_root = etree.fromstring(zin.read("[Content_Types].xml"))
        _ensure_content_types(ct_root)

        rels_name = "word/_rels/document.xml.rels"
        rels_root = etree.fromstring(zin.read(rels_name))
        _ensure_document_rels(rels_root)

        overrides = {
            "word/document.xml": _xml_bytes(doc_root),
            "word/comments.xml": _xml_bytes(comments_root),
            "[Content_Types].xml": _xml_bytes(ct_root),
            rels_name: _xml_bytes(rels_root),
        }

        with zipfile.ZipFile(TMP, "w", zipfile.ZIP_DEFLATED) as zout:
            for info in zin.infolist():
                name = info.filename
                if name in overrides:
                    zout.writestr(name, overrides[name])
                else:
                    zout.writestr(name, zin.read(name))
            if "word/comments.xml" not in zin.namelist():
                zout.writestr("word/comments.xml", overrides["word/comments.xml"])

    os.replace(TMP, DOCX)
    print(DOCX)


if __name__ == "__main__":
    main()
