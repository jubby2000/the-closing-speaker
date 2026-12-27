#!/usr/bin/env python3
"""Build a cleaned copy of the quotes database.

Reads  app/src/main/assets/quotes.db        (never modified)
Writes app/src/main/assets/quotes_clean.db

Changes
-------
Quote column  -> HTML (show with HtmlCompat.fromHtml)
  ^^^ ... ^^^   inner quote  -> curly single quotes
  ###  ###      bold         -> <b>
  ***  ***      italic       -> <i>
  ___  ___      underline    -> <u>   (only exactly three underscores;
                                       longer runs are fill-in blanks)
  & < >         escaped
  newlines      -> <br>
  runs of spaces/tabs collapsed, line edges trimmed
New column QuotePlain -> same text with no tags, for search.
Reference column -> plain text; ^^^ ... ^^^ becomes curly double quotes
  (in that column the marks wrap talk and article titles).

Open or close is decided from the characters around each mark, not by
counting, so excerpts with one lone mark still convert correctly.
"""
import html
import re
import shutil
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/assets/quotes.db"
DST = ROOT / "app/src/main/assets/quotes_clean.db"

# Quotes whose last ^^^ is a stray (hand-checked).
STRAY_LAST_MARK = {420, 1045}

# Hand-checked typos in the source text: id -> [(old, new), ...]
LITERAL_FIXES = {
    376: [("**Sariah***", "***Sariah***"), ("(Jehovah)….^^^…", "(Jehovah)….…")],
}

HYMN_ID = 1426
HYMN_START = "^^^Come, O thou King of Kings!"
HYMN_END = "(^^^***Come, O Thou King of Kings***,^^^ Hymns, no. 59)"

OPEN_AFTER = set(" \t\n([{\u2014\u2013-/>")  # chars that may precede an opening mark


def convert_marks(text, open_ch, close_ch):
    """Replace each ^^^ by an opening or closing character."""
    out = []
    i = 0
    while True:
        j = text.find("^^^", i)
        if j < 0:
            out.append(text[i:])
            break
        out.append(text[i:j])
        prev = text[j - 1] if j > 0 else "\n"
        nxt = text[j + 3] if j + 3 < len(text) else "\n"
        is_open = prev in OPEN_AFTER and not nxt.isspace()
        out.append(open_ch if is_open else close_ch)
        i = j + 3
    return "".join(out)


def pair_tokens(text, token, tag, problems, rid):
    """Replace token pairs by <tag>...</tag>. Unpaired last token is dropped."""
    if token == "___":
        pattern = re.compile(r"(?<!_)___(?!_)")
    else:
        pattern = re.compile(re.escape(token))
    parts = pattern.split(text)
    if len(parts) == 1:
        return text
    if (len(parts) - 1) % 2 == 1:
        problems.append((rid, f"odd number of {token}"))
        parts = parts[:-2] + [parts[-2] + parts[-1]]
    out = [parts[0]]
    for n, part in enumerate(parts[1:]):
        out.append(("<%s>" if n % 2 == 0 else "</%s>") % tag)
        out.append(part)
    return "".join(out)


def tidy_lines(text):
    lines = [re.sub(r"[ \t]+", " ", ln).strip() for ln in text.split("\n")]
    while lines and not lines[0]:
        lines.pop(0)
    while lines and not lines[-1]:
        lines.pop()
    return lines


def clean_quote(rid, text, problems):
    text = text or ""
    text = text.strip()
    if rid in STRAY_LAST_MARK and text.endswith("^^^"):
        text = text[:-3].rstrip()
    for old, new in LITERAL_FIXES.get(rid, []):
        if old not in text:
            problems.append((rid, f"literal fix not found: {old!r}"))
        text = text.replace(old, new)
    if rid == HYMN_ID:
        text = text.replace(HYMN_START, "[[HYMN]]" + HYMN_START[3:])
        text = text.replace(HYMN_END, "(***Come, O Thou King of Kings***, Hymns, no. 59)[[/HYMN]]")

    text = html.escape(text, quote=False)  # & < >
    for token, tag in (("###", "b"), ("***", "i"), ("___", "u")):
        text = pair_tokens(text, token, tag, problems, rid)
    text = convert_marks(text, "\u2018", "\u2019")

    lines = tidy_lines(text)
    out_html = "<br>".join(lines)
    out_html = out_html.replace("[[HYMN]]", "<blockquote>").replace("[[/HYMN]]", "</blockquote>")
    out_html = re.sub(r"(?:<br>)+<blockquote>", "<blockquote>", out_html)
    out_html = re.sub(r"</blockquote>(?:<br>)+", "</blockquote>", out_html)

    plain = re.sub(r"</?(?:b|i|u|blockquote)>", "", out_html.replace("<br>", "\n"))
    plain = html.unescape(plain)
    return out_html, plain


def main():
    if not SRC.exists():
        sys.exit(f"missing {SRC}")
    shutil.copyfile(SRC, DST)
    con = sqlite3.connect(DST)
    cur = con.cursor()
    cols = [r[1] for r in cur.execute("PRAGMA table_info(quotes)")]
    if "QuotePlain" not in cols:
        cur.execute("ALTER TABLE quotes ADD COLUMN QuotePlain TEXT")

    problems = []
    rows = cur.execute("SELECT _id, Quote, Reference FROM quotes").fetchall()
    for rid, quote, ref in rows:
        q_html, q_plain = clean_quote(rid, quote, problems)
        new_ref = ref
        if ref and "^^^" in ref:
            new_ref = convert_marks(ref, "\u201c", "\u201d")
        cur.execute(
            "UPDATE quotes SET Quote=?, QuotePlain=?, Reference=? WHERE _id=?",
            (q_html, q_plain, new_ref, rid),
        )
    con.commit()

    # Checks
    left = cur.execute(
        "SELECT COUNT(*) FROM quotes WHERE instr(Quote,'^^^')>0 OR instr(Quote,'###')>0 "
        "OR instr(Quote,'***')>0 OR instr(Reference,'^^^')>0"
    ).fetchone()[0]
    bad_tags = 0
    for (q,) in cur.execute("SELECT Quote FROM quotes"):
        for tag in ("b", "i", "u", "blockquote"):
            if q.count(f"<{tag}>") != q.count(f"</{tag}>"):
                bad_tags += 1
    con.execute("VACUUM")
    con.close()

    print(f"rows converted: {len(rows)}")
    print(f"marks left over: {left}")
    print(f"rows with unbalanced tags: {bad_tags}")
    for rid, msg in problems:
        print(f"problem #{rid}: {msg}")


if __name__ == "__main__":
    main()
