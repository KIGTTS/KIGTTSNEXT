"""Prepare a static family without modifying upstream font files."""
import hashlib
from pathlib import Path
import zipfile

from fontTools.ttLib import TTFont
import requests

from font_source_assets import original_assets, source_urls


def prepare_family(lock, project, primary, notices, folder):
    family = lock["family"]
    weights = project / "weights"
    weights.mkdir(exist_ok=True)
    with TTFont(primary) as font:
        name = font["name"].getBestFamilyName()
        seen = {font["OS/2"].usWeightClass}
    extras = []
    with requests.Session() as session:
        for member in family["faces"]:
            spec = {**lock, **member}
            filename = source_urls(spec)[2]
            target = weights / filename
            if not target.exists():
                target.write_bytes(original_assets(spec, session)[0])
            if hashlib.sha256(target.read_bytes()).hexdigest() != member["sha256"]:
                raise ValueError(f"Unexpected font hash for {filename}")
            with TTFont(target) as font:
                weight = font["OS/2"].usWeightClass
                if (font["name"].getBestFamilyName() != name or weight != member["weight"]
                        or weight in seen or "fvar" in font):
                    raise ValueError(f"Wrong family or weight for {filename}")
                if any(ord(ch) not in font.getBestCmap() for ch in lock["previewText"] + lock["iconText"]):
                    raise ValueError(f"Missing sample glyphs in {filename}")
                seen.add(weight)
            extras.append(target.relative_to(project).as_posix())

    # Older apps can select all unmodified files from this ZIP in the system picker.
    if Path(family["zip"]).name != family["zip"] or not family["zip"].endswith(".zip"):
        raise ValueError("Invalid family archive name")
    archive = folder / "families" / family["zip"]
    archive.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive, "w") as out:
        for path in [primary, *(project / file for file in extras + notices)]:
            out.writestr(zipfile.ZipInfo(path.name), path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
    return extras
