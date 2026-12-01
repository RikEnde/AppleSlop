; SPDX-License-Identifier: BSD-3-Clause
; All sixteen colours, shapes and lines in Apple II 40x48 lo-res graphics.
; Rectangle commands draw the palette, triangle, circle and nested frames;
; the crossing diagonals are plotted one pixel at a time. No floating point.
; Press a fresh key after drawing to restore text mode and return to BASIC.
; Code/data at $6000, scratch at $6800; preserve the two zero-page pointers.
ptr = $06
saved = $6800
left = $6802
right = $6803
top = $6804
bottom = $6805
color = $6806
px = $6807
py = $6808
ink = $6809
keep = $680A
line = $680B

* = $6000
start   LDA ptr
        STA saved
        LDA ptr+1
        STA saved+1
        CLD
        LDA #0
        STA ptr
        LDA #4
        STA ptr+1
        LDA #0
        LDY #0
clear   STA (ptr),Y
        INY
        BNE clear
        INC ptr+1
        LDX ptr+1
        CPX #8
        BNE clear
        BIT $C050
        BIT $C052
        BIT $C054
        BIT $C056
        LDA #<shapes             ; Reset the command reader, so CALL can repeat
        STA readbyte+1
        LDA #>shapes
        STA readbyte+2
command JSR readbyte
        CMP #255
        BEQ lines
        STA left
        JSR readbyte
        STA right
        JSR readbyte
        STA top
        JSR readbyte
        STA bottom
        JSR readbyte
        STA color
        JSR box
        JMP command

lines   LDA #0
        STA line
nextdot LDA line
        CLC
        ADC #1
        STA color
        LDA line
        CLC
        ADC #25
        STA py
        LDA line
        CLC
        ADC #4
        STA px
        JSR dot
        LDA #16
        SEC
        SBC line
        STA px
        JSR dot
        INC line
        LDA line
        CMP #13
        BNE nextdot

done    BIT $C010
wait    LDA $C000
        BPL wait
        BIT $C010
        BIT $C051
        JSR $FC58               ; HOME
        LDA saved
        STA ptr
        LDA saved+1
        STA ptr+1
        RTS

; Read a byte from the rectangle command stream.
readbyte LDA shapes
        INC readbyte+1
        BNE readok
        INC readbyte+2
readok  RTS

; Inclusive rectangle left..right, top..bottom, in color.
box     LDA top
        STA py
boxrow  LDA left
        STA px
boxdot  JSR dot
        INC px
        LDA right
        CMP px
        BCS boxdot
        INC py
        LDA bottom
        CMP py
        BCS boxrow
        RTS

; Plot (px,py). Two vertically adjacent pixels share one screen byte.
dot     LDA py
        LSR A
        TAX
        LDA rowlo,X
        STA ptr
        LDA rowhi,X
        STA ptr+1
        LDA #$F0
        STA keep
        LDA color
        STA ink
        LDA py
        AND #1
        BEQ store
        LDA #$0F
        STA keep
        ASL ink
        ASL ink
        ASL ink
        ASL ink
store   LDY px
        LDA (ptr),Y
        AND keep
        ORA ink
        STA (ptr),Y
        RTS

; Screen rows use the same interleaving as the text page.
rowlo .byte $00,$80,$00,$80,$00,$80,$00,$80,$28,$A8,$28,$A8,$28,$A8,$28,$A8,$50,$D0,$50,$D0,$50,$D0,$50,$D0
rowhi .byte $04,$04,$05,$05,$06,$06,$07,$07,$04,$04,$05,$05,$06,$06,$07,$07,$04,$04,$05,$05,$06,$06,$07,$07

; Rectangle commands: left, right, top, bottom, colour; $FF ends the list.
shapes .byte 3,36,1,1,15
       .byte 3,36,7,7,15
       .byte 3,3,1,7,15
       .byte 36,36,1,7,15
       .byte 4,5,2,6,0
       .byte 6,7,2,6,1
       .byte 8,9,2,6,2
       .byte 10,11,2,6,3
       .byte 12,13,2,6,4
       .byte 14,15,2,6,5
       .byte 16,17,2,6,6
       .byte 18,19,2,6,7
       .byte 20,21,2,6,8
       .byte 22,23,2,6,9
       .byte 24,25,2,6,10
       .byte 26,27,2,6,11
       .byte 28,29,2,6,12
       .byte 30,31,2,6,13
       .byte 32,33,2,6,14
       .byte 34,35,2,6,15
       .byte 2,11,11,21,6
       .byte 2,11,11,11,14
       .byte 2,11,21,21,14
       .byte 2,2,11,21,14
       .byte 11,11,11,21,14
       .byte 20,20,11,11,1
       .byte 20,20,12,12,2
       .byte 19,21,13,13,3
       .byte 19,21,14,14,4
       .byte 18,22,15,15,5
       .byte 18,22,16,16,6
       .byte 17,23,17,17,7
       .byte 17,23,18,18,8
       .byte 16,24,19,19,9
       .byte 16,24,20,20,10
       .byte 15,25,21,21,11
       .byte 33,33,11,11,9
       .byte 30,36,12,12,9
       .byte 29,37,13,13,9
       .byte 29,37,14,14,9
       .byte 29,37,15,15,9
       .byte 28,38,16,16,9
       .byte 29,37,17,17,9
       .byte 29,37,18,18,9
       .byte 29,37,19,19,9
       .byte 30,36,20,20,9
       .byte 33,33,21,21,9
       .byte 31,33,13,13,13
       .byte 30,30,14,14,13
       .byte 2,18,25,25,12
       .byte 2,2,25,37,12
       .byte 23,38,25,25,15
       .byte 23,38,37,37,15
       .byte 23,23,25,37,15
       .byte 38,38,25,37,15
       .byte 24,37,26,26,13
       .byte 24,37,36,36,13
       .byte 24,24,26,36,13
       .byte 37,37,26,36,13
       .byte 25,36,27,27,11
       .byte 25,36,35,35,11
       .byte 25,25,27,35,11
       .byte 36,36,27,35,11
       .byte 26,35,28,28,9
       .byte 26,35,34,34,9
       .byte 26,26,28,34,9
       .byte 35,35,28,34,9
       .byte 27,34,29,29,7
       .byte 27,34,33,33,7
       .byte 27,27,29,33,7
       .byte 34,34,29,33,7
       .byte 28,33,30,30,5
       .byte 28,33,32,32,5
       .byte 28,28,30,32,5
       .byte 33,33,30,32,5
       .byte 255
