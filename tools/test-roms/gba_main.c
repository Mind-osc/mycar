// myCar Games test ROM for the Game Boy Advance. Not a game: it counts its starts in the
// cartridge's SRAM (first byte), plays a square-wave tone, and draws a bar that moves right
// while RIGHT is held, on a background whose colour depends on the number of starts.
typedef unsigned short u16;
typedef unsigned char u8;

#define REG16(a) (*(volatile u16*) (a))
#define DISPCNT REG16(0x04000000)
#define VCOUNT REG16(0x04000006)
#define SOUND1CNT_H REG16(0x04000062)
#define SOUND1CNT_X REG16(0x04000064)
#define SOUNDCNT_L REG16(0x04000080)
#define SOUNDCNT_H REG16(0x04000082)
#define SOUNDCNT_X REG16(0x04000084)
#define KEYINPUT REG16(0x04000130)
#define VRAM ((volatile u16*) 0x06000000)
#define SRAM ((volatile u8*) 0x0E000000)

static void fill(u16 colour) {
	for (int i = 0; i < 240 * 160; ++i) {
		VRAM[i] = colour;
	}
}

void main(void) {
	u8 starts = SRAM[0] + 1;
	SRAM[0] = starts;
	DISPCNT = 3 | (1 << 10);
	u16 background = (u16) ((starts & 0x1F) << 10 | 0x0008);
	fill(background);
	SOUNDCNT_X = 0x80;
	SOUNDCNT_L = 0x1177;
	SOUNDCNT_H = 0x0002;
	SOUND1CNT_H = 0xF080;
	SOUND1CNT_X = 0x8000 | 1750;
	int x = 0;
	for (;;) {
		while (VCOUNT >= 160) {
		}
		while (VCOUNT < 160) {
		}
		u16 keys = ~KEYINPUT & 0x3FF;
		if (keys & (1 << 4)) {
			for (int y = 0; y < 160; ++y) {
				VRAM[y * 240 + x] = background;
			}
			x = (x + 1) % 224;
		}
		for (int y = 40; y < 120; ++y) {
			for (int w = 0; w < 16; ++w) {
				VRAM[y * 240 + x + w] = 0x7FFF;
			}
		}
	}
}
