# Cross-development programs

`colors.asm` quickly draws all 16 lo-res colours, a rectangle, a triangle, a
circle, crossing lines and nested frames. Press any key to return to BASIC.
`colors-basic.bas` draws the same design using Applesoft graphics commands,
with four text rows; this educational version takes longer to draw.

`hcolors.asm` shows the eight hi-res `HCOLOR` values as bars, then an orange
circle, a blue triangle and a violet square inside a green one, with labels in
the four text rows of mixed mode. Hi-res colour is an NTSC artefact: a lone dot
is violet or green by its column, or blue or orange when its byte has bit 7
set, and two dots side by side are white. That is why thin white seams appear
where green meets violet: their dots meet there, as on a real Apple II.
Those six colours are all hi-res has, so there is no red: orange is the
nearest. Lo-res has it as `COLOR=1`, the first swatch after black in
`colors.asm`.
`hcolors-basic.bas` draws the same picture with `HCOLOR` and `HPLOT`.

`hello.bas` prints an Applesoft greeting. `greeting.asm` prints through the
monitor's COUT routine. `mandelbrot.asm` draws the Mandelbrot set in hi-res
graphics, using the sibling examples' 4.12 fixed-point calculation and 32
iterations. It calculates the upper half and mirrors it below, at 140 two-dot
pixels by 192 lines. Escape bands cycle through violet, green and white; the
set is black. Drawing takes several minutes at emulated speed. Wait for it to
finish, then press a key to return to BASIC.
Only these examples and this README are tracked;
add an explicit `.gitignore` exception for other sources you want to share.

```sh
./run.sh --run programs/hello.bas
./run.sh --run programs/colors.asm
./run.sh --run programs/hcolors.asm
./run.sh --run programs/greeting.asm --break 6000
./run.sh --run programs/mandelbrot.asm
./gradlew :devkit:buildPrograms
./gradlew :devkit:run --args="--symbols -o build/game.dsk programs/greeting.asm"
./gradlew :devkit:run --args="-o build/multi.dsk programs/hello.bas programs/greeting.asm"
```

The `devkit` command accepts `-o FILE`, `--name NAME`, `--exec LABEL_OR_HEX`,
`--symbols`, and `--all DIR`. `--name` and `--exec` require one source; `--all`
builds each source into its own disk in the `-o` directory (default `DIR/build`).
Without `-o`, a single disk is written beside the first source with `.dsk` in
place of its extension. Errors identify the source and line when available.

## BASIC

`.bas` is Applesoft BASIC, with ASCII text converted to uppercase. Line numbers
are optional: unnumbered lines get the preceding number plus 10, starting at
10. Numbers must increase and fit 0–63999. Blank lines are ignored; a numbered
empty line is rejected. Source lines are limited to 239 characters after
trimming. Strings, REM comments and DATA fields retain their text; elsewhere
spaces are removed and keywords become Applesoft tokens. `?` means PRINT.

These are Applesoft programs, not BBC BASIC or Commodore BASIC programs. Use
`HOME`, `CALL`, `CHR$` and the Apple graphics statements as appropriate. The host
accepts ASCII punctuation that cannot be typed on an original Plus keyboard.
Programs must fit below DOS at $9600. Programs needing more memory or unusual
load addresses require their own loader.

## Assembly

The assembler uses the same syntax as the C64 devkit. Machine addresses and
character encoding differ; BBC inline-assembler syntax is not accepted.

```asm
cout = $FDED
* = $6000
start   LDA #'A'
        ORA #$80
        JSR cout
        RTS
```

- Set the origin with `* = address`; labels are `name` or `name:`. Constants
  use `name = expression`. Labels and constants are case sensitive.
- One statement per line; `;` begins a comment. Mnemonics ignore case.
- Numbers are decimal, `$` hex or `%` binary; `'A'` is an ASCII character.
- Expressions support `+ - * /`, bitwise `& | ^ ~`, shifts `<< >>`, parentheses,
  and unary `<`/`>` to take the low/high byte. `*` is the current address.
- `.byte`, `.word` and `.text` emit data; strings are uppercase ASCII, not
  PETSCII. Double a quote inside a string. `.word` is little endian.
- Only documented NMOS 6502 opcodes are accepted. Forward references work;
  addressing sizes are fixed on the first pass. An unresolved address uses
  absolute addressing even if it later resolves to zero page.

$6000 is a useful origin for short examples with DOS loaded. Avoid BASIC,
stack, screen, I/O, ROM and DOS memory unless your program manages them.
COUT ($FDED) expects bit 7 set on printable characters. End with RTS to return
to Applesoft's CALL. `--symbols` prints labels for use with `--break`.

## Disks and loading

Output is a bootable 140 KiB DOS-order `.dsk`. The devkit copies the bundled
DOS 3.3 master disk's boot tracks and creates a fresh catalog and free-space
bitmap. Each source becomes one DOS file: type A for BASIC, type B for machine
code. Names default to the source stem in capitals, truncated to 30 characters.
They must start with a letter and contain only capitals, digits, spaces, `-`,
`.` or `+`, without trailing spaces. Duplicate names are rejected.

A HELLO program is added unless a source already uses that name. DOS runs HELLO
at boot; the generated one prints a ready message. A supplied HELLO must be
BASIC and runs once at boot, including with `--run`. Other programs stay in the catalog until loaded. After boot:

```text
CATALOG
RUN HELLO
BLOAD GREETING
CALL 24576
```

`BRUN GREETING` starts at its load address. For a different entry point, use
BLOAD followed by CALL at the decimal address printed by `--exec`; DOS binary
files store a load address and length, not a separate execution address.
`--exec` affects the devkit's reported CALL address, not BRUN or later `--run`
invocations on the disk image.

`--run SOURCE` builds a disk, boots DOS and types RUN or BLOAD/CALL. `--disk SOURCE`
and the Insert Disk menu just insert it; power cycle to boot a newly inserted
source disk, or load its named file under an already-running DOS. Source-built
disks stay in memory until Save Disk As, and never overwrite their source.
WAV tape generation and ProDOS output are not provided by the devkit.

DOS boot tracks remain third-party software; see [disk licensing](../disks/README.md).
