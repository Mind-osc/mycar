#!/bin/sh
# Builds the Game Boy Advance test ROM: make_gba.sh out.gba [clang-bin-dir]
# Needs clang, ld.lld and llvm-objcopy (the Android NDK's do).
set -e
here=$(cd "$(dirname "$0")" && pwd)
out=$1
bin=${2:+$2/}
work=$(mktemp -d)
flags="--target=armv4t-none-eabi -marm -mfloat-abi=soft -ffreestanding -fno-builtin -nostdlib -O2"
"${bin}clang" $flags -c "$here/gba_crt0.s" -o "$work/crt0.o"
"${bin}clang" $flags -c "$here/gba_main.c" -o "$work/main.o"
"${bin}ld.lld" -T "$here/gba.ld" "$work/crt0.o" "$work/main.o" -o "$work/rom.elf"
"${bin}llvm-objcopy" -O binary "$work/rom.elf" "$work/rom.bin"
python3 - "$work/rom.bin" "$out" <<'PY'
import sys
rom = bytearray(open(sys.argv[1], "rb").read())
rom += bytes(-len(rom) % 0x100)
rom[0xBD] = (-(sum(rom[0xA0:0xBD]) + 0x19)) & 0xFF
open(sys.argv[2], "wb").write(rom)
PY
rm -rf "$work"
