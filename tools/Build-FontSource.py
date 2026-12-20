"""Prepare the KIGTTS font catalog, outline previews and upstream license notices."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import requests
from urllib.parse import quote, unquote
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from font_source_assets import license_filename, original_assets, source_urls

BASE = "https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Fonts/resolve/master/"
LOCK = Path(__file__).resolve().parent.parent / "distribution/font-sources.json"

def digest(data):
    return hashlib.sha256(data).hexdigest()

def outline(data, text="你好，KIGTTS"):
    font = TTFont(io.BytesIO(data))
    glyphs = font.getGlyphSet(location={"wght": 400} if "fvar" in font else None)
    cmap = font.getBestCmap()
    scale = 100 / font["head"].unitsPerEm
    paths = []
    x = 16
    for char in text:
        if ord(char) not in cmap: raise ValueError(f"Preview glyph missing: {char}")
        name = cmap[ord(char)]
        pen = SVGPathPen(glyphs)
        glyphs[name].draw(TransformPen(pen, (scale, 0, 0, -scale, x, 118)))
        paths.append(f'<path d="{pen.getCommands()}"/>')
        x += glyphs[name].width * scale
    font.close()
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {max(x+16, 880):.2f} 160"><g fill="#ffffff">'
            + "".join(paths) + "</g></svg>\n").encode()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", default=".tools/font-source")
    parser.add_argument("--legacy-folder", help="Optional original legacy font export; files must match the source lock")
    args = parser.parse_args()
    out = Path(args.output); out.mkdir(parents=True, exist_ok=True)
    session = requests.Session()
    previous = {e["id"]: e for e in json.loads((out / "index.json").read_text(encoding="utf-8"))["fonts"]} if (out / "index.json").exists() else {}
    source = json.loads(LOCK.read_text(encoding="utf-8"))
    locks = {font["id"]: font for font in source["fonts"]}
    entries = []
    for locked in locks.values():
        key, name = locked["id"], locked["name"]
        url = locked["upstream"]
        source_urls(locked)
        # Published 1.0.0 packages are immutable. Keep verified originals pinned to their upstream revision.
        if key in previous:
            entry = previous[key]
            if entry["sha256"] != locked["sha256"] or entry["upstream"] != url: raise ValueError("Published font differs from lock")
            for field, hash_field in (("url", "sha256"), ("preview", "previewSha256")):
                if not entry[field].startswith(BASE): raise ValueError("Unexpected cached URL")
                cached = (out / unquote(entry[field][len(BASE):])).resolve()
                if not cached.is_relative_to(out.resolve()) or digest(cached.read_bytes()) != entry[hash_field]:
                    raise ValueError("Cached font asset mismatch")
            if digest((out / f"fonts/{key}/{license_filename(locked)}").read_bytes()) != locked["licenseSha256"]:
                raise ValueError("Font license mismatch")
            entries.append(entry)
            continue
        data, license_data, filename = original_assets(locked, session, args.legacy_folder)
        relative = f"fonts/{key}/{filename}"
        target = out / relative; target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        license_name = license_filename(locked)
        target.with_name(license_name).write_bytes(license_data)
        text = locked["previewText"]
        svg = outline(data, text); preview = f"previews/{key}.svg"
        (out / "previews").mkdir(exist_ok=True); (out / preview).write_bytes(svg)
        entries.append(dict(id=key, name=name, url=BASE + quote(relative), sha256=digest(data), bytes=len(data),
                            preview=BASE + preview, previewSha256=digest(svg), license=locked.get("license", "SIL OFL 1.1"),
                            licenseUrl=BASE + f"fonts/{key}/{license_name}", upstream=url, previewText=text))
    for entry in entries:
        locked = locks[entry["id"]]
        entry["homepage"] = locked["homepage"]
        if (notice := locked.get("noticeText")):
            path = f"fonts/{entry['id']}/NOTICE.txt"
            data = (notice.rstrip() + "\n").encode("utf-8")
            (out / path).write_bytes(data)
            entry.update(noticeUrl=BASE + path, noticeSha256=digest(data))
        with TTFont(out / unquote(entry["url"][len(BASE):])) as font:
            entry["axes"] = [dict(tag=a.axisTag, min=a.minValue, default=a.defaultValue, max=a.maxValue) for a in font["fvar"].axes] if "fvar" in font else []
    (out / "index.json").write_text(json.dumps(dict(schemaVersion=1, name="KIGTTS 字体库", fonts=entries), ensure_ascii=False, indent=2)+"\n", encoding="utf-8", newline="\n")
    (out / "README.md").write_text("---\nlicense: other\n---\n# KIGTTS 字体库\n\n为 KIGTTS 提供字体、字形预览与上游许可证。带转换说明的字体随包保留 NOTICE。\n\n"
        +"\n".join(f"- [{e['name']}]({e['homepage']}) · [{e['license']}]({e['licenseUrl']})"
                   + (f" · [完整字重 ZIP]({BASE}families/{family['zip']}?view=false)"
                      if (family := locks[e['id']].get('family')) else "") for e in entries)
        +"\n", encoding="utf-8", newline="\n")
    print(json.dumps(dict(fonts=len(entries), sourceLock=str(LOCK), output=str(out)), ensure_ascii=False))

if __name__ == "__main__":
    main()
