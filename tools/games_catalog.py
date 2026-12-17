#!/usr/bin/env python3
"""Builds myCar's Games catalog (app/src/main/assets/games/catalog.json) from the Homebrew Hub
databases: gbdev/database (Game Boy, Game Boy Color) and gbadev-org/games (Game Boy Advance).

Homebrew Hub lets other apps redistribute an entry only when the entry allows it
(https://github.com/gbdev/database/tree/master/thirdparty): myCar keeps the games whose own
licence allows sharing them (open-source and Creative Commons licences) and those that opt in
with the generic "thirdparty" mark. Hackroms, tools, demos, music, NSFW entries, entries with
downloads disabled and commercial ones stay out. Every ROM is downloaded once here, checked to
be a Game Boy or Game Boy Advance cartridge and fingerprinted (SHA-256): the app downloads it
from the same commit and refuses anything else.

    python3 tools/games_catalog.py [output.json]

Needs git and network access to github.com and raw.githubusercontent.com.
"""
import datetime
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request

SOURCES = [
    ("gb", "gbdev/database", "master"),
    ("gba", "gbadev-org/games", "master"),
]
RAW = "https://raw.githubusercontent.com/{repo}/{commit}/entries/{slug}/{name}"
# Licences that let anyone share the game unchanged (spaces read as hyphens, any case).
FREE_LICENCES = re.compile(
    r"MIT|ZLIB|0BSD|ISC|UNLICENSE|WTFPL(-2\.0)?|CC0(-1\.0)?|APACHE-2\.0|MPL-2\.0|BSD-[23]-CLAUSE"
    r"|(L|A)?GPL-[23]\.0(-ONLY|-OR-LATER|\+)?|CC-BY(-NC)?(-SA|-ND)?(-[1-4]\.0)?")
ROM_EXTENSIONS = (".gb", ".gbc", ".gba")
MAX_ROM = 32 * 1024 * 1024
DESCRIPTION_MAX = 400


def free_licence(text):
    if not text or not isinstance(text, str):
        return False
    parts = [p.strip() for p in re.split(r"/|,| and ", text) if p.strip()]
    for part in parts:
        # "MIT / CC-BY-4.0 (Assets)": a note in brackets says what the licence covers.
        token = re.sub(r"\s*\(.*\)$", "", part).strip().replace(" ", "-").upper()
        if not FREE_LICENCES.fullmatch(token):
            return False
    return bool(parts)


def developer_names(value):
    if isinstance(value, str):
        return value.strip()
    if isinstance(value, dict):
        return str(value.get("name", "")).strip()
    if isinstance(value, list):
        return ", ".join(n for n in (developer_names(v) for v in value) if n)
    return ""


def rom_kind(data):
    if len(data) >= 0x108 and data[0x104:0x108] == bytes([0xCE, 0xED, 0x66, 0x66]):
        return "gb"
    if len(data) >= 0xC0 and data[3] == 0xEA and data[0xB2] == 0x96:
        return "gba"
    return None


def clone(repo, branch, where):
    url = f"https://github.com/{repo}.git"
    subprocess.run(["git", "clone", "-q", "--depth", "1", "--filter=blob:none", "--sparse",
                    "-b", branch, url, where], check=True)
    subprocess.run(["git", "-C", where, "sparse-checkout", "set", "--no-cone",
                    "/entries/*/game.json"], check=True)
    commit = subprocess.run(["git", "-C", where, "rev-parse", "HEAD"], check=True,
                            capture_output=True, text=True).stdout.strip()
    return commit


def download(url):
    request = urllib.request.Request(url, headers={"User-Agent": "myCar-games-catalog"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read(MAX_ROM + 1)


def pick_rom(files):
    roms = [f for f in files if isinstance(f, dict) and f.get("filename", "").lower().endswith(ROM_EXTENSIONS)
            and f.get("type", "rom") == "rom"]
    playable = [f for f in roms if f.get("playable")] or roms
    for f in playable:
        if f.get("default"):
            return f
    return playable[0] if playable else None


def entries(source_id, repo, commit, folder):
    base = os.path.join(folder, "entries")
    for slug in sorted(os.listdir(base)):
        path = os.path.join(base, slug, "game.json")
        try:
            with open(path, encoding="utf-8") as f:
                game = json.load(f)
        except (OSError, ValueError):
            continue
        if game.get("typetag") != "game":
            continue
        if game.get("nsfw") or game.get("commercial"):
            continue
        if (game.get("use-requirements") or {}).get("disable-downloads"):
            continue
        licence = game.get("gameLicense") or game.get("license")
        third = game.get("thirdparty") or game.get("third-party") or []
        if not free_licence(licence) and "thirdparty" not in third:
            continue
        rom = pick_rom(game.get("files") or [])
        if not rom or (rom.get("use-requirements") or {}).get("disable-downloads"):
            continue
        yield slug, game, rom, licence


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        os.path.dirname(__file__), "..", "app", "src", "main", "assets", "games", "catalog.json")
    games = []
    sources = []
    with tempfile.TemporaryDirectory() as work:
        for source_id, repo, branch in SOURCES:
            folder = os.path.join(work, source_id)
            commit = clone(repo, branch, folder)
            sources.append({"id": source_id, "repo": repo, "commit": commit})
            for slug, game, rom, licence in entries(source_id, repo, commit, folder):
                name = rom["filename"]
                url = RAW.format(repo=repo, commit=commit, slug=urllib.parse.quote(slug),
                                 name=urllib.parse.quote(name))
                try:
                    data = download(url)
                except Exception as error:  # noqa: BLE001 - one entry less, never the catalog
                    print(f"skip {slug}: {error}", file=sys.stderr)
                    continue
                kind = rom_kind(data)
                if len(data) > MAX_ROM or kind != source_id:
                    print(f"skip {slug}: not a {source_id} cartridge", file=sys.stderr)
                    continue
                description = " ".join(str(game.get("description") or "").split())
                if len(description) > DESCRIPTION_MAX:
                    description = description[:DESCRIPTION_MAX - 1].rstrip() + "…"
                screenshots = [s for s in (game.get("screenshots") or [])
                               if isinstance(s, str) and s.lower().endswith((".png", ".jpg", ".jpeg", ".gif", ".webp"))]
                entry = {
                    "slug": slug,
                    "source": source_id,
                    "title": str(game.get("title") or slug).strip(),
                    "developer": developer_names(game.get("developer")),
                    "platform": game.get("platform") or ("GBA" if source_id == "gba" else "GB"),
                    "license": licence or "thirdparty",
                    "tags": [t for t in (game.get("tags") or []) if isinstance(t, str) and not t.startswith("event:")][:6],
                    "rom": name,
                    "size": len(data),
                    "sha256": hashlib.sha256(data).hexdigest(),
                    "screenshots": screenshots[:4],
                }
                if description:
                    entry["description"] = description
                for key in ("repository", "website", "date"):
                    if isinstance(game.get(key), str) and game.get(key):
                        entry[key] = game[key]
                games.append(entry)
                print(f"ok {source_id} {slug} ({entry['license']}, {len(data)} bytes)", file=sys.stderr)
    games.sort(key=lambda g: g["title"].lower())
    catalog = {
        "version": 1,
        "generated": datetime.date.today().isoformat(),
        "raw": RAW,
        "sources": sources,
        "games": games,
    }
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(f"{len(games)} games -> {out}", file=sys.stderr)


if __name__ == "__main__":
    main()
