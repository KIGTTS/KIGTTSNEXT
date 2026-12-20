"""Sign new KPM font resources and preserve existing releases."""
import argparse
from datetime import datetime, timezone
import importlib.util
import json
from pathlib import Path
from urllib.parse import quote, unquote
import shutil
import hashlib
import jsonschema
import xml.etree.ElementTree as ET
from font_icon import font_icon
from font_source_copy import COPY, font_description
from font_family import prepare_family

ROOT = Path(__file__).resolve().parent.parent
BASE = "https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Fonts/resolve/master/"

def catalog_icon(folder, font, original, locked):
    icon = folder / "kpm/icons" / (font["id"] + ".svg")
    icon.parent.mkdir(parents=True, exist_ok=True)
    text = locked[font["id"]]["iconText"]
    data = font_icon(original.read_bytes(), text).encode("utf-8")
    icon.write_bytes(data)
    return font["id"] + "-icon", dict(url=BASE + "kpm/icons/" + font["id"] + ".svg",
        sha256=hashlib.sha256(data).hexdigest(), bytes=len(data), width=128, height=128, alt=font["name"] + " · " + text)

def refresh_icons(folder):
    """Refresh display assets only; signed font packages and release metadata remain untouched."""
    folder = Path(folder).resolve()
    legacy = json.loads((folder / "index.json").read_text(encoding="utf-8"))
    catalog_file = folder / "kpm/index.json"
    catalog = json.loads(catalog_file.read_text(encoding="utf-8"))
    locked = {font["id"]: font for font in json.loads((ROOT / "distribution/font-sources.json").read_text(encoding="utf-8"))["fonts"]}
    verified = []
    for font in legacy["fonts"]:
        if font["id"] not in locked or not font["url"].startswith(BASE): raise ValueError("Unexpected font source")
        original = (folder / unquote(font["url"][len(BASE):])).resolve()
        if not original.is_relative_to(folder) or hashlib.sha256(original.read_bytes()).hexdigest() != font["sha256"]:
            raise ValueError("Font asset mismatch")
        verified.append((font, original))
    for font, original in verified:
        key, asset = catalog_icon(folder, font, original, locked)
        catalog["assets"][key] = asset
    for package in catalog["packages"]:
        if package.get("resourceType") == "FONT" and package.get("icon", {}).get("image"):
            package["icon"]["monochrome"] = True
    jsonschema.Draft202012Validator(json.loads((ROOT / "distribution/kpm-catalog.schema.json").read_text(encoding="utf-8"))).validate(catalog)
    catalog_file.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    return catalog_file

def build(folder, private_key):
    folder = Path(folder).resolve()
    spec = importlib.util.spec_from_file_location("resource_builder", ROOT / "tools/Build-ResourcePackage.py")
    builder = importlib.util.module_from_spec(spec); spec.loader.exec_module(builder)
    legacy = json.loads((folder / "index.json").read_text(encoding="utf-8"))
    source = json.loads((ROOT / "distribution/font-sources.json").read_text(encoding="utf-8"))
    locked = {font["id"]: font for font in source["fonts"]}
    target = folder / "kpm/index.json"
    catalog = json.loads(target.read_text(encoding="utf-8")) if target.exists() else dict(
        schemaVersion=2, kind="RESOURCES", id="kigtts.fonts", name="KIGTTS 字体库", description="给文字换一种表情。",
        homepage="https://github.com/KIGTTS/KPM", icon=dict(symbol="font_download"), assets={}, packages=[])
    if catalog["id"] != "kigtts.fonts":
        raise ValueError("Invalid existing font source")
    retained = {p["id"]: p for p in catalog["packages"]}
    available = {"fonts." + font["id"] for font in legacy["fonts"]}
    if not set(retained).issubset(available):
        raise ValueError("Published font is missing from the source lock")
    packages, assets = [], catalog["assets"]

    def add_source_metadata(package, font, definition):
        package["homepage"] = definition["homepage"]
        if "tags" in definition:
            package["tags"] = definition["tags"]
        localizations = package.setdefault("localizations", {})
        for locale in COPY:
            variant = package if locale == "zh-CN" else localizations.setdefault(locale, {})
            if "summaries" in definition:
                variant["summary"] = definition["summaries"][locale]
            variant["description"] = font_description(font, definition, locale)
        packages.append(package)

    for font in legacy["fonts"]:
        key = font["id"]
        package_id = "fonts." + key
        lock = locked[key]
        family = lock.get("family")
        if package_id in retained and not family:
            add_source_metadata(retained[package_id], font, lock)
            continue
        def verified(field, digest_field=None):
            if not font[field].startswith(BASE): raise ValueError("Unexpected font source")
            local = (folder / unquote(font[field][len(BASE):])).resolve()
            if not local.is_relative_to(folder) or not local.is_file(): raise ValueError("Missing font asset")
            if digest_field and builder.digest(local.read_bytes()) != font[digest_field]: raise ValueError("Font asset mismatch")
            return local
        original = verified("url", "sha256")
        preview = verified("preview", "previewSha256")
        license_file = verified("licenseUrl")
        if builder.digest(license_file.read_bytes()) != lock["licenseSha256"]:
            raise ValueError("Font license differs from source lock")
        project = ROOT / ".tools/font-kpm-projects" / key
        project.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(original, project / original.name)
        shutil.copyfile(license_file, project / license_file.name)
        notices = [license_file.name]
        if "noticeUrl" in font:
            notice = verified("noticeUrl", "noticeSha256")
            shutil.copyfile(notice, project / notice.name)
            notices.append(notice.name)
        definition = dict(id=package_id, name=font["name"], version="1.0.0", versionCode=10000,
                          resourceType="FONT", licenses=notices)
        if family:
            definition.update(version=family["version"], versionCode=family["versionCode"],
                              fontWeights=prepare_family(lock, project, original, notices, folder))
        (project / "package.json").write_text(json.dumps(definition, ensure_ascii=False), encoding="utf-8")
        (project / "content.json").write_text(json.dumps(dict(payload=original.name)), encoding="utf-8")
        relative = f"kpm/{package_id}-{definition['version']}.kigresource"
        release = builder.build(project, folder / relative, private_key)
        release.update(mirrors=[dict(name="魔搭", url=BASE + quote(relative))], permissions=[], permissionPurposes={}, notes="添加后可在外观的字体列表中选择。")
        if family:
            release["notes"] = f"包含 {1 + len(family['faces'])} 档字重。"
        if package_id in retained:
            package = retained[package_id]
            latest = package["releases"][0]
            if release.get("expectedPublisher") != latest.get("expectedPublisher"):
                raise ValueError("Font publisher changed")
            if release["versionCode"] > latest["versionCode"]:
                package["releases"].insert(0, release)
            elif (release["versionCode"], release["sha256"]) != (latest["versionCode"], latest["sha256"]):
                raise ValueError("Published font release differs from source lock")
            add_source_metadata(package, font, lock)
            continue
        # Use an opaque pale plate so the outlined glyphs remain legible in either theme.
        svg = preview.read_text(encoding="utf-8")
        bounds = ET.fromstring(svg).attrib["viewBox"].split()
        width, height = float(bounds[2]), float(bounds[3])
        svg = svg.replace('<g fill="#ffffff">', f'<rect width="{width}" height="{height}" rx="16" fill="#E0EFF0"/><g fill="#145B60">')
        artwork = folder / "kpm/previews" / (font["id"] + ".svg")
        artwork.parent.mkdir(parents=True, exist_ok=True); artwork.write_text(svg, encoding="utf-8", newline="\n")
        assets[font["id"]] = dict(url=BASE + "kpm/previews/" + font["id"] + ".svg", sha256=builder.digest(artwork.read_bytes()), bytes=artwork.stat().st_size,
                                  width=int(width + .5), height=int(height + .5), alt=font["name"] + "字形预览")
        icon_key, assets_icon = catalog_icon(folder, font, original, locked)
        assets[icon_key] = assets_icon
        weight = next((a for a in font.get("axes", []) if a["tag"] == "wght"), None)
        weight_note = f" · 可变字重 {weight['min']:g}–{weight['max']:g}" if weight else ""
        package = dict(id=definition["id"], name=font["name"], summary=font.get("previewText", "你好，KIGTTS") + weight_note, resourceType="FONT",
                             category="外观", license=font["license"], icon=dict(image=icon_key, monochrome=True),
                             thumbnails=[font["id"]], releases=[release])
        add_source_metadata(package, font, lock)
    catalog["packages"] = packages
    catalog["updatedAt"] = datetime.now(timezone.utc).isoformat()
    catalog.pop("readme", None)
    for locale in list(catalog.get("localizations", {})):
        variant = catalog["localizations"][locale]
        variant.pop("readme", None)
        if not variant:
            del catalog["localizations"][locale]
    jsonschema.Draft202012Validator(json.loads((ROOT / "distribution/kpm-catalog.schema.json").read_text(encoding="utf-8"))).validate(catalog)
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    return target

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--folder", default=".tools/font-source")
    parser.add_argument("--private-key")
    parser.add_argument("--icons-only", action="store_true", help="Refresh themeable icons without rebuilding or signing font packages")
    args = parser.parse_args()
    if not args.icons_only and not args.private_key: parser.error("--private-key is required unless --icons-only is used")
    print(refresh_icons(args.folder) if args.icons_only else build(args.folder, args.private_key))
