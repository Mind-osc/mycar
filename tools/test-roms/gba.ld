ENTRY(_entry)
SECTIONS {
	. = 0x08000000;
	.text : { *(.header) *(.text*) *(.rodata*) }
	/DISCARD/ : { *(.ARM.exidx*) *(.ARM.attributes) *(.comment) *(.data*) *(.bss*) }
}
