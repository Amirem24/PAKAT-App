#!/usr/bin/env python3
"""16 KB page-size compatibility check for every native library in the APK.

For each .so: (1) its data offset inside the APK zip must be 16 KB-aligned
(uncompressed entries are mmap'd straight from the zip), and (2) every
PT_LOAD segment's p_align must be >= 16384. This is the APK-side half of the
16 KB requirement (spec 01 §3.1, Risk R3); the runtime half is the 16 KB
emulator/device run tracked in the M1 checklist.

Usage: check-16kb.py <apk>
Exit code 1 (with a per-library report) if anything is misaligned.
"""
import struct
import sys
import zipfile

PAGE = 16384


def data_offset(zf: zipfile.ZipFile, info: zipfile.ZipInfo) -> int:
    """Absolute offset of the entry's data inside the zip file."""
    zf.fp.seek(info.header_offset)
    header = zf.fp.read(30)
    assert header[:4] == b"PK\x03\x04", "bad local header"
    name_len, extra_len = struct.unpack_from("<HH", header, 26)
    return info.header_offset + 30 + name_len + extra_len


def pt_load_alignments(blob: bytes) -> list[int]:
    """p_align of every PT_LOAD program header in an ELF blob."""
    assert blob[:4] == b"\x7fELF", "not an ELF"
    is_64 = blob[4] == 2
    aligns = []
    if is_64:
        (phoff,) = struct.unpack_from("<Q", blob, 0x20)
        (phentsize,) = struct.unpack_from("<H", blob, 0x36)
        (phnum,) = struct.unpack_from("<H", blob, 0x38)
        for i in range(phnum):
            off = phoff + i * phentsize
            (p_type,) = struct.unpack_from("<I", blob, off)
            if p_type == 1:  # PT_LOAD
                (p_align,) = struct.unpack_from("<Q", blob, off + 48)
                aligns.append(p_align)
    else:
        # ELF32: e_phoff is at 0x1C (0x20 is e_shoff; ELF64 differs here).
        (phoff,) = struct.unpack_from("<I", blob, 0x1C)
        (phentsize,) = struct.unpack_from("<H", blob, 0x2A)
        (phnum,) = struct.unpack_from("<H", blob, 0x2C)
        for i in range(phnum):
            off = phoff + i * phentsize
            (p_type,) = struct.unpack_from("<I", blob, off)
            if p_type == 1:  # PT_LOAD
                (p_align,) = struct.unpack_from("<I", blob, off + 28)
                aligns.append(p_align)
    return aligns


def main() -> int:
    apk = sys.argv[1]
    failures = []
    checked = 0
    with zipfile.ZipFile(apk) as zf:
        for info in zf.infolist():
            if not info.filename.endswith(".so"):
                continue
            checked += 1
            offset = data_offset(zf, info)
            aligns = pt_load_alignments(zf.read(info.filename))
            problems = []
            if info.compress_type == zipfile.ZIP_STORED and offset % PAGE != 0:
                problems.append(f"zip data offset {offset} not 16K-aligned")
            if not aligns:
                problems.append("no PT_LOAD segments found")
            elif min(aligns) < PAGE:
                problems.append(f"PT_LOAD p_align min {min(aligns)} < {PAGE}")
            status = "OK " if not problems else "FAIL"
            print(f"[{status}] {info.filename}: offset={offset}, "
                  f"PT_LOAD aligns={aligns}" + (f" — {'; '.join(problems)}" if problems else ""))
            if problems:
                failures.append(info.filename)
    print(f"16KB check: {checked} native libraries, {len(failures)} failing")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
