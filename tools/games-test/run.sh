#!/bin/sh
# Builds Games' native core for the desktop and plays the test ROMs on it: frames, keys,
# sound, save states and battery memory. run.sh [dir with clang, ld.lld and llvm-objcopy]
set -e
here=$(cd "$(dirname "$0")" && pwd)
work=${GAMES_TEST_DIR:-$(mktemp -d)}
python3 "$here/../test-roms/make_gb.py" "$work/test.gb"
"$here/../test-roms/make_gba.sh" "$work/test.gba" "$1"
cmake -S "$here" -B "$work/build" -DCMAKE_BUILD_TYPE=Release > "$work/cmake.log"
cmake --build "$work/build" --parallel > "$work/build.log"
cp "$here/main.c" "$work/main.c"
"$work/build/gamestest" "$work"
