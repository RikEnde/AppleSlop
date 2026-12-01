; SPDX-FileCopyrightText: 2026 The AppleIIslop contributors
; SPDX-License-Identifier: BSD-3-Clause
;
; The eight HCOLOR values of Apple II hi-res graphics, as bars, and filled
; shapes in each of the colours: an orange circle, a blue triangle, and a
; violet square inside a green one. Mixed mode labels the bars underneath.
;
; Hi-res colour is an artefact of NTSC. Each byte holds seven dots, bit 0
; leftmost. A lone dot in an even column is violet and in an odd column green;
; bit 7 of the byte delays its dots by half a dot, which turns violet into blue
; and green into orange. Two dots side by side are white. So a colour is a
; pattern of every other dot, and because seven is odd, the pattern differs
; between even and odd bytes: green is $2A in an even byte and $55 in an odd
; one. Bit 7 is shared by the whole byte, so one byte can't hold green and
; orange together; at such a boundary a colour wins and the other fringes.
;
; Those six are all there is: there is no red in hi-res, and orange is the
; nearest. Lo-res has it (COLOR=1), because each lo-res block picks one of 16
; dot patterns; double hi-res, on a 128K Apple IIe, brings the 16 to 140 x 192.
;
; Spans are drawn a dot at a time at the edges and a byte at a time inside.
; Press a fresh key after drawing to restore text mode and return to BASIC.
; Code and data at $6000, scratch at $6800, screen at $2000-$3FFF; the four
; zero-page bytes at $06-$09 are put back.
ptr = $06                       ; screen address
tab = $08                       ; table address
saved = $6800
colour = $6804
top = $6805
bottom = $6806
xl = $6807                      ; span from xl to xr, inclusive; 16 bits each
xr = $6809
col = $680B                     ; byte column 0-39 and dot 0-6 in it
dotno = $680C
count = $680D                   ; dots left after this one, 16 bits
ty = $680F                      ; line 0-191
i = $6810
cx = $6811
hw = $6812
n = $6813
pat = $6814
mask = $6815
tmp = $6816
rem = $6817

* = $6000
start   LDX #3
savezp  LDA ptr,X
        STA saved,X
        DEX
        BPL savezp
        CLD
        LDA #0                  ; Clear hi-res page 1
        STA ptr
        LDA #$20
        STA ptr+1
        LDY #0
        LDA #0
clear   STA (ptr),Y
        INY
        BNE clear
        INC ptr+1
        LDX ptr+1
        CPX #$40
        BNE clear
        BIT $C050               ; Graphics, mixed with text, page 1, hi-res
        BIT $C053
        BIT $C054
        BIT $C057

        LDX #0                  ; The four lines of text under the picture
textrow LDA trowlo,X
        STA ptr
        LDA trowhi,X
        STA ptr+1
        LDA labello,X
        STA tab
        LDA labelhi,X
        STA tab+1
        LDY #39
tchar   LDA (tab),Y
        ORA #$80                ; Normal video, not inverse or flashing
        STA (ptr),Y
        DEY
        BPL tchar
        INX
        CPX #4
        BNE textrow

        LDA #<rects             ; Reset the command reader, so CALL can repeat
        STA readbyte+1
        LDA #>rects
        STA readbyte+2
command JSR readbyte
        CMP #255
        BEQ shapes
        STA colour
        JSR readbyte
        STA top
        JSR readbyte
        STA bottom
        JSR readbyte
        STA xl
        JSR readbyte
        STA xl+1
        JSR readbyte
        STA xr
        JSR readbyte
        STA xr+1
        JSR rect
        JMP command

shapes  LDA #<circle            ; Orange circle, centre (50, 116)
        STA tab
        LDA #>circle
        STA tab+1
        LDA #50
        STA cx
        LDA #80
        STA top
        LDA #73
        STA n
        LDA #5
        STA colour
        JSR shape
        LDA #<triangle          ; Blue triangle, apex at (140, 80)
        STA tab
        LDA #>triangle
        STA tab+1
        LDA #140
        STA cx
        LDA #6
        STA colour
        JSR shape

done    BIT $C010
wait    LDA $C000
        BPL wait
        BIT $C010
        BIT $C051               ; Text, full screen
        BIT $C052
        JSR $FC58               ; HOME
        LDX #3
restore LDA saved,X
        STA ptr,X
        DEX
        BPL restore
        RTS

; Read a byte from the rectangle command stream.
readbyte LDA rects
        INC readbyte+1
        BNE readok
        INC readbyte+2
readok  RTS

; Fill lines top..bottom from xl to xr in colour.
rect    LDA top
        STA ty
rectrow JSR span
        LDA ty
        CMP bottom
        BEQ rectok
        INC ty
        JMP rectrow
rectok  RTS

; A shape of n lines from top, centred on cx, each line as wide as twice the
; half-width in the table at tab, plus one.
shape   LDA #0
        STA i
shapeln LDY i
        LDA (tab),Y
        STA hw
        LDA cx
        SEC
        SBC hw
        STA xl
        LDA #0
        SBC #0
        STA xl+1
        LDA cx
        CLC
        ADC hw
        STA xr
        LDA #0
        ADC #0
        STA xr+1
        LDA top
        CLC
        ADC i
        STA ty
        JSR span
        INC i
        LDA i
        CMP n
        BNE shapeln
        RTS

; Draw line ty from dot xl to dot xr in colour.
span    LDA xl                  ; col, dotno = xl / 7, xl mod 7
        STA rem
        LDA xl+1
        STA rem+1
        LDA #0
        STA col
div56   LDA rem+1               ; Eight bytes (56 dots) at a time, then one
        BNE sub56
        LDA rem
        CMP #56
        BCC div7
sub56   LDA rem
        SEC
        SBC #56
        STA rem
        LDA rem+1
        SBC #0
        STA rem+1
        LDA col
        CLC
        ADC #8
        STA col
        JMP div56
div7    LDA rem
        CMP #7
        BCC divok
        SBC #7                  ; Carry is set
        STA rem
        INC col
        JMP div7
divok   LDA rem
        STA dotno
        LDA xr                  ; count = xr - xl
        SEC
        SBC xl
        STA count
        LDA xr+1
        SBC xl+1
        STA count+1
        LDA ty
        JSR rowaddr
spandot LDY col                 ; The colour's pattern for an even or odd byte
        LDX colour
        TYA
        LSR A
        BCS oddcol
        LDA evenpat,X
        BCC havepat
oddcol  LDA oddpat,X
havepat STA pat
        LDA dotno                 ; Seven dots or more from a byte's start: the whole byte
        BNE onedot
        LDA count+1
        BNE whole
        LDA count
        CMP #6
        BCC onedot
whole   LDA pat
        STA (ptr),Y
        INC col
        LDA count
        SEC
        SBC #7
        STA count
        LDA count+1
        SBC #0
        STA count+1
        BCS spandot             ; No borrow: dots left
        RTS
onedot  LDX dotno                 ; byte = byte without the dot, the dot from the pattern, bit 7 from the pattern
        LDA masks,X
        STA mask
        EOR #$7F
        AND (ptr),Y
        STA tmp
        LDA pat
        AND mask
        ORA tmp
        STA tmp
        LDA pat
        AND #$80
        ORA tmp
        STA (ptr),Y
        INC dotno
        LDA dotno
        CMP #7
        BNE nextdot
        LDA #0
        STA dotno
        INC col
nextdot LDA count
        BNE declo
        LDA count+1
        BEQ spanok
        DEC count+1
declo   DEC count
        JMP spandot
spanok  RTS

; ptr = the address of line A: $2000 + (A & 7) * $400 + (A / 8 & 7) * $80 + (A / 64) * 40.
rowaddr STA ty
        AND #7
        ASL A
        ASL A
        ORA #$20
        STA ptr+1
        LDA ty
        LSR A
        LSR A
        LSR A
        AND #7
        LSR A                   ; Bits 1-2 into the high byte, bit 0 into carry
        ORA ptr+1
        STA ptr+1
        LDA #0
        ROR A                   ; Carry into bit 7
        STA ptr
        LDA ty
        LSR A
        LSR A
        LSR A
        LSR A
        LSR A
        LSR A
        TAX
        LDA ptr
        CLC
        ADC times40,X
        STA ptr
        RTS

times40 .byte 0,40,80
masks   .byte 1,2,4,8,16,32,64

; HCOLOR 0-7: black, green, violet, white, black, orange, blue, white.
evenpat .byte $00,$2A,$55,$7F,$80,$AA,$D5,$FF
oddpat  .byte $00,$55,$2A,$7F,$80,$D5,$AA,$FF

; Rectangle commands: colour, top, bottom, left, right; colour $FF ends the list.
rects   .byte 3,2,2
        .word 0,279
        .byte 3,71,71
        .word 0,279
        .byte 0,4,69
        .word 0,34
        .byte 1,4,69
        .word 35,69
        .byte 2,4,69
        .word 70,104
        .byte 3,4,69
        .word 105,139
        .byte 4,4,69
        .word 140,174
        .byte 5,4,69
        .word 175,209
        .byte 6,4,69
        .word 210,244
        .byte 7,4,69
        .word 245,279
        .byte 1,82,150
        .word 200,270
        .byte 2,98,134
        .word 218,252
        .byte 255

; Half-widths: INT(1.094 * SQR(36^2 - (I-36)^2) + .5), the 1.094 because
; hi-res dots are narrower than lines are tall; and INT(I * 5/8 + .5).
circle  .byte 0,9,13,16,18,20,22,23,25,26,27,28,29,30,31,32
        .byte 33,33,34,35,35,36,36,37,37,38,38,38,38,39,39,39
        .byte 39,39,39,39,39,39,39,39,39,39,39,39,38,38,38,38
        .byte 37,37,36,36,35,35,34,33,33,32,31,30,29,28,27,26
        .byte 25,23,22,20,18,16,13,9,0
triangle .byte 0,1,1,2,3,3,4,4,5,6,6,7,8,8,9,9
        .byte 10,11,11,12,13,13,14,14,15,16,16,17,18,18,19,19
        .byte 20,21,21,22,23,23,24,24,25,26,26,27,28,28,29,29
        .byte 30,31,31,32,33,33,34,34,35,36,36,37,38,38,39,39
        .byte 40,41,41,42,43,43,44,44,45

; Text lines 21-24 of the screen, and what goes on them.
trowlo  .byte $50,$D0,$50,$D0
trowhi  .byte $06,$06,$07,$07
labello .byte <line1,<line2,<line3,<line4
labelhi .byte >line1,>line2,>line3,>line4
line1   .text "  0    1    2    3    4    5    6    7  "
line2   .text " BLK  GRN  VIO  WHT  BLK  ORG  BLU  WHT "
line3   .text "  HCOLOR 0-3: BIT 7 OFF  4-7: BIT 7 ON  "
line4   .text "        PRESS ANY KEY FOR BASIC         "
