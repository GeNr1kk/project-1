"""Only clean a completed RedHero trial in the local laboratory."""
import ctypes
import os
from pathlib import Path
import re
import shutil
import stat

LAB = Path(__file__).resolve().parents[2] / ".lab" / "red"
PROTECTED = set("""
Arches Bow Grand Ground Guild Health Hunt Motion Party PartyB PartyC PartyD
PartyE Patrol Quest Range Retake Roads Sky Theatre Valor Veteran Weave Westway
""".lower().split())
PLAYER = "00000000-0000-4000-8000-000000001200.dat"


def plain(path):
    info = path.lstat()
    return not (stat.S_ISLNK(info.st_mode) or
                getattr(info, "st_file_attributes", 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT)


def identify(name, keep=False):
    if keep or name.lower() in PROTECTED or not re.fullmatch(r"[A-Za-z][A-Za-z0-9_-]{0,63}", name):
        return None
    folder = LAB / "saves" / name
    try:
        if not all(plain(p) and p.is_dir() for p in (LAB.parent, LAB, folder.parent, folder)):
            return None
        if folder.resolve(strict=True) != folder or (folder / ".keep").exists():
            return None
        if (folder / "level.dat").is_file():
            return folder.stat().st_ino or None
    except OSError:
        return None


def success(name, text):
    if re.search(r"TRIAL (FAIL|ERROR)|AssertionError|Crash report|/FATAL", text, re.I):
        return False
    pos = 0
    for token in ("RedHero[local:", "TRIAL PASS ", "TRIAL DONE",
                  f"ThreadedAnvilChunkStorage ({name}): All chunks are saved",
                  "ThreadedAnvilChunkStorage: All dimensions are saved"):
        index = text.find(token, pos)
        if index < 0:
            return False
        pos = index + len(token)
    return True


def unlocked(lock):
    if os.name != "nt":
        return False
    api = ctypes.WinDLL("kernel32", use_last_error=True)
    api.CreateFileW.restype = ctypes.c_void_p
    handle = api.CreateFileW(str(lock), 0x80000000, 0, None, 3, 0, None)
    if handle in (None, ctypes.c_void_p(-1).value):
        return False
    return bool(api.CloseHandle(ctypes.c_void_p(handle)))


def finish(name, identity, code):
    if not identity or code != 0 or identify(name) != identity:
        return False
    folder = LAB / "saves" / name
    log = LAB / (name + ".log")
    if not plain(log) or not success(name, log.read_text("ascii", errors="replace")):
        return False
    if not (folder / "playerdata" / PLAYER).is_file():
        return False

    def abort(error):
        raise error

    for parent, dirs, files in os.walk(folder, onerror=abort):
        for child in dirs + files:
            entry = Path(parent) / child
            if not plain(entry) or (child in files and entry.stat().st_nlink != 1):
                return False
    if identify(name) != identity or not unlocked(folder / "session.lock"):
        return False
    shutil.rmtree(folder)
    return True
