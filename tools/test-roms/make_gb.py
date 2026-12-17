#!/usr/bin/env python3
"""A tiny Game Boy test ROM made by myCar, for the Games tests and the car preview.

Not a game: it counts its starts in the cartridge's battery memory (MBC1 + RAM + battery,
first byte at 0xA000), plays a square-wave tone, draws vertical stripes and scrolls them while
RIGHT is held. The header carries only the first four bytes mGBA checks to recognise a Game
Boy cartridge (it boots without the console's boot program).

    python3 make_gb.py out.gb
"""
import sys


def assemble():
    code = bytearray()
    labels = {}
    fixups = []  # (position, label) for jr offsets

    def emit(*values):
        code.extend(values)

    def label(name):
        labels[name] = len(code)

    def jr(op, name):
        emit(op, 0)
        fixups.append((len(code) - 1, name))

    def ldh_w(reg, value):  # ld a,value ; ldh (reg),a
        emit(0x3E, value, 0xE0, reg)

    def wait_ly(op, name):  # loop while LY != 144 (jr nz) or LY == 144 (jr z)
        label(name)
        emit(0xF0, 0x44, 0xFE, 144)
        jr(op, name)

    emit(0xF3)  # di
    emit(0x31, 0xFE, 0xFF)  # ld sp,0xFFFE
    emit(0x3E, 0x0A, 0xEA, 0x00, 0x00)  # enable cartridge RAM
    emit(0x21, 0x00, 0xA0, 0x34)  # ld hl,0xA000 ; inc (hl): one more start
    wait_ly(0x20, "vblank1")
    emit(0xAF, 0xE0, 0x40)  # xor a ; ldh (LCDC),a: screen off
    emit(0x21, 0x10, 0x80, 0x3E, 0xFF, 0x06, 16)  # tile 1: all colour 3
    label("tile1")
    emit(0x22, 0x05)
    jr(0x20, "tile1")
    emit(0x21, 0x00, 0x80, 0xAF, 0x06, 16)  # tile 0: all colour 0
    label("tile0")
    emit(0x22, 0x05)
    jr(0x20, "tile0")
    emit(0x21, 0x00, 0x98, 0x01, 0x00, 0x04)  # background map: 1024 entries
    label("map")
    emit(0x7D, 0xE6, 0x01, 0x22, 0x0B, 0x78, 0xB1)  # ld a,l ; and 1 ; ld (hl+),a ; dec bc
    jr(0x20, "map")
    ldh_w(0x47, 0xE4)  # palette
    ldh_w(0x40, 0x91)  # screen on, background on
    ldh_w(0x26, 0x80)  # sound on
    ldh_w(0x24, 0x77)
    ldh_w(0x25, 0xFF)
    ldh_w(0x11, 0x80)  # square wave, half duty
    ldh_w(0x12, 0xF0)  # full volume, no envelope
    ldh_w(0x13, 0x00)
    ldh_w(0x14, 0x86)  # start, 256 Hz
    label("main")
    wait_ly(0x20, "vblank2")
    ldh_w(0x00, 0x20)  # directions
    emit(0xF0, 0x00, 0xF0, 0x00, 0xCB, 0x47)  # read twice ; bit 0 (RIGHT, 0 = held)
    jr(0x20, "released")
    emit(0xF0, 0x43, 0x3C, 0xE0, 0x43)  # SCX += 1
    label("released")
    wait_ly(0x28, "drawing")
    emit(0xC3, 0, 0)  # jp main
    main_jump = len(code) - 2
    for position, name in fixups:
        offset = labels[name] - (position + 1)
        assert -128 <= offset <= 127, name
        code[position] = offset & 0xFF
    return code, labels["main"], main_jump


def build():
    code, main, main_jump = assemble()
    base = 0x150
    target = base + main
    code[main_jump] = target & 0xFF
    code[main_jump + 1] = target >> 8
    rom = bytearray(0x8000)
    rom[0x100:0x104] = bytes([0x00, 0xC3, 0x50, 0x01])  # nop ; jp 0x150
    rom[0x104:0x108] = bytes([0xCE, 0xED, 0x66, 0x66])  # what mGBA checks
    rom[0x134:0x13F] = b"MYCAR TEST\0"
    rom[0x147] = 0x03  # MBC1 + RAM + battery
    rom[0x148] = 0x00  # 32 KB
    rom[0x149] = 0x02  # 8 KB of RAM
    rom[0x14A] = 0x01
    checksum = 0
    for value in rom[0x134:0x14D]:
        checksum = (checksum - value - 1) & 0xFF
    rom[0x14D] = checksum
    rom[base:base + len(code)] = code
    total = sum(rom) - rom[0x14E] - rom[0x14F]
    rom[0x14E] = (total >> 8) & 0xFF
    rom[0x14F] = total & 0xFF
    return bytes(rom)


if __name__ == "__main__":
    with open(sys.argv[1], "wb") as out:
        out.write(build())
