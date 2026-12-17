@ myCar Games test ROM for the Game Boy Advance: entry and header. Only what mGBA needs to
@ recognise and start it without the console's BIOS (no logo).
	.section .header, "ax"
	.arm
	.global _entry
_entry:
	b	_start
	.space	0x9C
	.ascii	"MYCAR TEST  "
	.ascii	"MCTE"
	.ascii	"01"
	.byte	0x96, 0x00, 0x00
	.space	7
	.byte	0x00, 0x00
	.space	2
_start:
	mov	r0, #0x12
	msr	cpsr_c, r0
	ldr	sp, =0x03007FA0
	mov	r0, #0x1F
	msr	cpsr_c, r0
	ldr	sp, =0x03007F00
	ldr	r0, =main
	bx	r0
	.ltorg
	@ Tells mGBA the cartridge has battery-backed SRAM.
	.ascii	"SRAM_V113"
	.align	2
