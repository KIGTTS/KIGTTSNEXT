"""Load hash-pinned originals, including an explicitly selected legacy font export."""
import hashlib
import io
import re
import tarfile
import zipfile
from pathlib import Path
from urllib.parse import unquote, urlparse

from fontTools.ttLib import TTFont

FONT_MIRROR = "https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Fonts/resolve/master/"
FONT_LICENSES = {
    "SIL OFL 1.1": ("OFL.txt", "SIL OPEN FONT LICENSE", "Version 1.1"),
    "Apache-2.0": ("LICENSE.txt", "Apache License", "Version 2.0"),
}


def license_filename(locked):
    return FONT_LICENSES[locked.get("license", "SIL OFL 1.1")][0]


def validate_license(locked, data):
    _, heading, version = FONT_LICENSES[locked.get("license", "SIL OFL 1.1")]
    notice = data.decode("utf-8-sig")
    if heading not in notice or version not in notice:
        raise ValueError(f"Expected original {locked.get('license', 'SIL OFL 1.1')} notice")


def _release_source(locked, url):
    release, asset, license = map(urlparse, (locked["upstream"], url, locked["licenseUpstream"]))
    release_parts = release.path.strip("/").split("/")
    asset_parts = asset.path.strip("/").split("/")
    license_parts = license.path.strip("/").split("/")
    if (release.scheme != "https" or release.hostname != "github.com" or len(release_parts) != 5
            or release_parts[2:4] != ["releases", "tag"] or asset.scheme != release.scheme
            or asset.hostname != release.hostname or len(asset_parts) != 6
            or asset_parts[:2] != release_parts[:2] or asset_parts[2:4] != ["releases", "download"]
            or asset_parts[4] != release_parts[4] or license.scheme != "https"
            or license.hostname != "raw.githubusercontent.com" or len(license_parts) < 4
            or license_parts[:2] != release_parts[:2] or not re.fullmatch(r"[a-f0-9]{40}", license_parts[2])):
        raise ValueError("Font release and license must use the same pinned upstream project")
    return url, locked["licenseUpstream"]


def _archive_source(locked):
    archive = locked["archive"]
    url = archive["url"]
    parsed = urlparse(url)
    license_url = locked.get("licenseUpstream", url)
    if not re.fullmatch(r"[a-f0-9]{64}", archive["sha256"]) or parsed.scheme != "https":
        raise ValueError("Expected a pinned upstream font archive")
    if parsed.hostname == "github.com":
        _release_source(locked, url)
    elif not (parsed.hostname == "deb.debian.org" and
              parsed.path.startswith("/debian/pool/main/f/fonts-wqy-microhei/") and
              parsed.path.endswith(".orig.tar.gz") and license_url == url and "license" in archive):
        raise ValueError("Unexpected upstream font archive")
    return url, license_url, locked.get("filename", Path(archive["font"]).name)


def source_urls(locked):
    upstream = locked["upstream"]
    parsed = urlparse(upstream)
    if parsed.scheme != "https" or parsed.hostname not in ("github.com", "raw.githubusercontent.com", "sourceforge.net"):
        raise ValueError("Unexpected upstream")
    filename = None
    if "archive" in locked:
        font_url, license_url, filename = _archive_source(locked)
    elif "releaseAsset" in locked:
        font_url, license_url = _release_source(locked, locked["releaseAsset"])
    elif "legacyFiles" in locked:
        font_url = locked["downloadUrl"]
        license_url = locked["licenseDownloadUrl"]
        if not all(url.startswith(FONT_MIRROR + "fonts/" + locked["id"] + "/") for url in (font_url, license_url)):
            raise ValueError("Unexpected legacy font mirror")
    elif "licenseUpstream" in locked:
        license_url = locked["licenseUpstream"]
        license_parsed = urlparse(license_url)
        parts = parsed.path.strip("/").split("/")
        license_parts = license_parsed.path.strip("/").split("/")
        if (parsed.hostname != "raw.githubusercontent.com" or len(parts) < 4
                or not re.fullmatch(r"[a-f0-9]{40}", parts[2])
                or license_parsed.scheme != "https" or license_parsed.hostname != parsed.hostname
                or license_parts[:3] != parts[:3] or len(license_parts) < 4):
            raise ValueError("Font and license must use the same pinned upstream revision")
        font_url = upstream
    else:
        if not upstream.startswith("https://raw.githubusercontent.com/google/fonts/"):
            raise ValueError("Unexpected upstream")
        font_url, license_url = upstream, upstream.rsplit("/", 1)[0] + "/OFL.txt"
    filename = filename or unquote(urlparse(font_url).path.rsplit("/", 1)[1])
    if Path(filename).name != filename or "\\" in filename or Path(filename).suffix.lower() not in (".ttf", ".otf"):
        raise ValueError("Unexpected font filename")
    return font_url, license_url, filename


def _archive_assets(locked, data):
    definition = locked["archive"]
    if hashlib.sha256(data).hexdigest() != definition["sha256"]:
        raise ValueError("Upstream archive differs from source lock")
    if definition["url"].endswith(".orig.tar.gz"):
        with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as archive:
            def read(name):
                member = archive.getmember(name)
                if not member.isfile() or member.size > 40 * 1024 * 1024:
                    raise ValueError("Invalid font archive member")
                return archive.extractfile(member).read()
            font, license_data = read(definition["font"]), read(definition["license"])
    else:
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            member = archive.getinfo(definition["font"])
            if member.is_dir() or member.file_size > 40 * 1024 * 1024:
                raise ValueError("Invalid font archive member")
            font, license_data = archive.read(member), None
    if "collectionIndex" in definition:
        with TTFont(io.BytesIO(font), fontNumber=definition["collectionIndex"], recalcTimestamp=False) as face:
            output = io.BytesIO()
            face.save(output)
            font = output.getvalue()
    return font, license_data


def original_assets(locked, session, legacy_folder=None):
    font_url, license_url, filename = source_urls(locked)
    if legacy_folder is not None and "legacyFiles" in locked:
        root = Path(legacy_folder).resolve()
        def read(field):
            path = (root / locked["legacyFiles"][field]).resolve()
            if not path.is_relative_to(root):
                raise ValueError("Legacy font path escapes source")
            return path.read_bytes()
        font, license_data = read("font"), read("license")
    else:
        def download(url):
            response = session.get(url, timeout=(15, 120))
            response.raise_for_status()
            return response.content
        if "archive" in locked:
            font, license_data = _archive_assets(locked, download(font_url))
            if license_data is None:
                license_data = download(license_url)
        else:
            font, license_data = download(font_url), download(license_url)
    for data, expected in ((font, locked["sha256"]), (license_data, locked["licenseSha256"])):
        if hashlib.sha256(data).hexdigest() != expected:
            raise ValueError("Font or license differs from source lock")
    if font[:4] not in (b"\x00\x01\x00\x00", b"OTTO") or len(font) > 40 * 1024 * 1024:
        raise ValueError("Invalid font payload")
    validate_license(locked, license_data)
    return font, license_data, filename
