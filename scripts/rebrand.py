#!/usr/bin/env python3
"""Rename the upstream project's identifiers to MegaPlayer across the tracked files.

Run it on a fresh upstream checkout before merging upstream changes, so both sides use the same names.
Safe to run twice. PROTECTED lists what must keep the old name, with the reason.
"""
import re
import subprocess
from pathlib import Path

ROOT = Path(subprocess.check_output(["git", "rev-parse", "--show-toplevel"], text=True).strip())

# Hand-written attribution, licence texts and this script.
SKIP_FILES = re.compile(
    r"^(README\.md|CLAUDE\.md|IDEAS\.md|LICENSE|NOTICE\.md|docs/translation-attribution\.md|scripts/rebrand\.py|\.gitmodules)$|(^|/)licenses/|NOTICES?\.md$|(^|/)LICENSE"
)

PROTECTED = [
    # Copyright notices: the GPL requires keeping them.
    r"Metrolist Project(?: \(C\)[^\n]*)?",
    r"Copyright[^\n]*Metrolist[^\n]*",
    # Where the code, translations and fixtures came from.
    r"the official Metrolist Android translations",
    r"MetrolistGroup/Metrolist/(?=(?:pull|issues)/\d|(?:commits?|tree|blob)/[0-9a-f]{40})",
    r"-- (?:Recorded schema from|Source:)[^\n]*",
    # External libraries and repositories.
    r"com[./]metrolist[./]innertubex",
    r"org[./]metrolist(?=[./])",
    r"com[._]github[._]MetrolistGroup",
    r"MetrolistGroup/(?:faraday|innertubex|metroproto|metroserver|quackjs|beatweave)",
    r"com[./]metrolist[./]music[./]listentogether[./]proto",
    # Upstream web service and links that only it handles.
    r"(?:[a-z0-9-]+\.)*metrolist\.(?:cc|internal)",
    r"https://app\.metrolist",
    r"(?i:metrolist)://",
    r'(?<=android:scheme=")metrolist(?=")',
    r'(?<=scheme == ")metrolist(?=")',
    r'(?<=protocol\.name == ")metrolist(?=")',
    r"(?<=x-scheme-handler/)metrolist(?=;)",
    r"(?<=<string>)metrolist(?=</string>)",
    r'(?<=scheme: String = ")metrolist(?=")',
    r"(?<=\[')metrolist(?=', 'metrolist-auth'\])",
    # Attribution shown on the About screen.
    r"(?:based on|основан на) Metrolist",
    # Redirect registered with the Discord application.
    r"metrolist-auth",
    # Wire protocol shared with other devices.
    r"metrolist-device-connect-v\d",
    r"_metrolist-connect",
    r"metrolist-(?=\$deviceId)",
    # Keys of data already saved on the phone; a new name would lose that data.
    r"metrolist_discord_token_key",
    r"metrolist\.settings\.secrets",
    r"metrolist_data_repairs",
    r"metrolist_security_migrations",
    r"metrolist_onboarding",
    r"METROLIST_LOCAL",
    r"METROLIST_TRANSLATION_V\d",
    r"metrolist:queue-source",
    r"metrolist-liked-order-v\d",
    r"#METROLIST:",
    r"metrolist-beats-\d",
]
PROTECTED_RE = re.compile("|".join(f"(?:{p})" for p in PROTECTED))

REPLACEMENTS = [
    (re.compile(r"MetrolistGroup/Metrolist"), "Galis228/MegaPlayer"),
    (re.compile(r"MetrolistGroup"), "Galis228"),
    (re.compile(r"metrolistgroup"), "galis228"),
    (re.compile(r"METROLIST"), "MEGAPLAYER"),
    (re.compile(r"Metro[Ll]ist"), "MegaPlayer"),
    (re.compile(r"metrolist"), "megaplayer"),
]


def plain(text: str) -> str:
    for pattern, new in REPLACEMENTS:
        text = pattern.sub(new, text)
    return text


def rebrand(text: str) -> str:
    out, last = [], 0
    for match in PROTECTED_RE.finditer(text):
        out += [plain(text[last : match.start()]), match.group()]
        last = match.end()
    return "".join(out + [plain(text[last:])])


def main() -> None:
    names = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode().split("\0")
    moves = []
    for name in filter(None, names):
        path = ROOT / name
        if SKIP_FILES.search(name) or not path.is_file() or path.is_symlink():
            if not re.search(r"(^|/)(licenses/|LICENSE|.*NOTICES?\.md)", name) or not re.search("metrolist", name, re.I):
                continue
        else:
            try:
                old = path.read_bytes().decode("utf-8")
            except UnicodeDecodeError:
                old = ""
            new = rebrand(old)
            if new != old:
                path.write_bytes(new.encode())
        target = plain(name)
        if target != name:
            moves.append((name, target))
    for name, target in moves:
        (ROOT / target).parent.mkdir(parents=True, exist_ok=True)
        (ROOT / name).rename(ROOT / target)
    for directory in sorted((p for p in ROOT.rglob("*etrolist*") if p.is_dir() and ".git" not in p.parts), reverse=True):
        for child in sorted((p for p in directory.rglob("*") if p.is_dir()), reverse=True):
            if not any(child.iterdir()):
                child.rmdir()
        if not any(directory.iterdir()):
            directory.rmdir()


if __name__ == "__main__":
    main()
