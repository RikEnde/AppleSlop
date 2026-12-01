; SPDX-FileCopyrightText: 2026 The AppleIIslop contributors
; SPDX-License-Identifier: BSD-3-Clause
;
; Mandelbrot: the sibling examples' 4.12 fixed-point calculation, 32 iterations,
; mirrored vertically. Apple II hi-res page 1, 140 two-dot pixels by 192 lines.
; Real -2.55 to 1.013, imaginary +/-1.189. Fifteen escape bands cycle through
; violet, green and white; the set is black. Bit 7 stays clear in every byte,
; so neighbouring pixels never change each other's colour phase.
; Press a fresh key after drawing finishes to return to BASIC.
;
; Code at $6000, scratch at $6800, screen at $2000-$3FFF. Save and restore
; Applesoft's zero page workspace; no ROM calls while it holds our variables.
cr      = $60
ci      = $62
zr      = $64
zi      = $66
zr2     = $68
zi2     = $6A
ar      = $6C
ai      = $6E
m1      = $70
m2      = $72
p       = $74
n       = $78
xc      = $79
yc      = $7A
rowtop  = $7B
rowbot  = $7D
mask    = $7F
shade   = $6800
bytecol = $6801
bits    = $6802
saved   = $6820

* = $6000
start   LDX #31
savezp  LDA $60,X
        STA saved,X
        DEX
        BPL savezp
        CLD
        LDA #0
        STA rowtop
        LDA #$20
        STA rowtop+1
        LDY #0
        LDA #0
clear   STA (rowtop),Y
        INY
        BNE clear
        INC rowtop+1
        LDX rowtop+1
        CPX #$40
        BNE clear
        BIT $C050               ; Graphics, full screen, page 1, hi-res
        BIT $C052
        BIT $C054
        BIT $C057
        LDA #$06                ; ci = 4870 / 4096, centred between rows 95/96
        STA ci
        LDA #$13
        STA ci+1
        LDA #0
        STA yc

scan    LDY yc
        LDA rowlo,Y
        STA rowtop
        LDA rowhi,Y
        STA rowtop+1
        LDA #191
        SEC
        SBC yc
        TAY
        LDA rowlo,Y
        STA rowbot
        LDA rowhi,Y
        STA rowbot+1
        LDA #1
        STA mask
        LDA #0
        STA bytecol
        STA xc
        LDA #$33                ; cr = -10445 / 4096
        STA cr
        LDA #$D7
        STA cr+1

pixel   LDA #0                  ; z = 0
        STA zr
        STA zr+1
        STA zi
        STA zi+1
        STA n

; ar = |zr|, ai = |zi|; escape if either is 2 or more.
iter    LDA zr+1
        BPL zrpos
        SEC
        LDA #0
        SBC zr
        STA ar
        LDA #0
        SBC zr+1
        JMP zrabs
zrpos   LDA zr
        STA ar
        LDA zr+1
zrabs   STA ar+1
        CMP #$20
        BCC ziabs
        JMP escape
ziabs   LDA zi+1
        BPL zipos
        SEC
        LDA #0
        SBC zi
        STA ai
        LDA #0
        SBC zi+1
        JMP zidone
zipos   LDA zi
        STA ai
        LDA zi+1
zidone  STA ai+1
        CMP #$20
        BCC squares
        JMP escape

squares LDA ar                  ; zr2 = ar * ar
        STA m1
        STA m2
        LDA ar+1
        STA m1+1
        STA m2+1
        JSR mul
        LDX #4
        JSR shr
        LDA p+1
        STA zr2
        LDA p+2
        STA zr2+1
        LDA ai                  ; zi2 = ai * ai
        STA m1
        STA m2
        LDA ai+1
        STA m1+1
        STA m2+1
        JSR mul
        LDX #4
        JSR shr
        LDA p+1
        STA zi2
        LDA p+2
        STA zi2+1
        CLC                     ; Escape if zr2 + zi2 >= 4
        LDA zr2
        ADC zi2
        LDA zr2+1
        ADC zi2+1
        CMP #$40
        BCC step
        JMP escape

step    LDA ar                  ; p = 2 * ar * ai
        STA m1
        LDA ar+1
        STA m1+1
        LDA ai
        STA m2
        LDA ai+1
        STA m2+1
        JSR mul
        LDX #3
        JSR shr
        LDA zr+1                ; With the sign of zr * zi
        EOR zi+1
        BPL positive
        SEC
        LDA #0
        SBC p+1
        STA p+1
        LDA #0
        SBC p+2
        STA p+2
positive CLC                    ; zi = p + ci
        LDA p+1
        ADC ci
        STA zi
        LDA p+2
        ADC ci+1
        STA zi+1
        SEC                     ; zr = zr2 - zi2 + cr
        LDA zr2
        SBC zi2
        STA zr
        LDA zr2+1
        SBC zi2+1
        STA zr+1
        CLC
        LDA zr
        ADC cr
        STA zr
        LDA zr+1
        ADC cr+1
        STA zr+1
        INC n
        LDA n
        CMP #32
        BEQ inside
        JMP iter

inside  LDA #0                  ; Black
        BEQ plot
escape  LDA n                   ; Preserve the original fifteen escape bands
mod15   CMP #15
        BCC band
        SBC #15
        JMP mod15
band    ADC #1
        TAX
        LDA palette,X

; Write two adjacent dots and their vertical mirror. Seven dots per byte
; means a pair may straddle two bytes. The mask advances even for black dots.
plot    STA shade
        LDA #2
        STA bits
plotbit LSR shade
        BCC advance
        LDY bytecol
        LDA (rowtop),Y
        ORA mask
        STA (rowtop),Y
        LDA (rowbot),Y
        ORA mask
        STA (rowbot),Y
advance ASL mask
        LDA mask
        CMP #$80
        BNE bitdone
        LDA #1
        STA mask
        INC bytecol
bitdone DEC bits
        BNE plotbit
        CLC                     ; cr += 105 / 4096
        LDA cr
        ADC #105
        STA cr
        BCC nextx
        INC cr+1
nextx   INC xc
        LDA xc
        CMP #140
        BEQ nextrow
        JMP pixel
nextrow SEC                     ; ci -= 51 / 4096
        LDA ci
        SBC #51
        STA ci
        BCS rowdone
        DEC ci+1
rowdone INC yc
        LDA yc
        CMP #96
        BEQ done
        JMP scan

done    BIT $C010               ; Discard keys pressed while calculating
wait    LDA $C000
        BPL wait
        BIT $C010
        BIT $C051               ; Text mode
        JSR $FC58               ; HOME: clear text before restoring the workspace
        LDX #31
restore LDA saved,X
        STA $60,X
        DEX
        BPL restore
        RTS

; p = m1 * m2, unsigned 16 x 16 bits. Shifts m2 out.
mul     LDA #0
        STA p+2
        STA p+3
        LDY #16
mulbit  LSR m2+1
        ROR m2
        BCC mulshift
        CLC
        LDA p+2
        ADC m1
        STA p+2
        LDA p+3
        ADC m1+1
        STA p+3
mulshift ROR p+3
        ROR p+2
        ROR p+1
        ROR p
        DEY
        BNE mulbit
        RTS

; Shift p+1..p+3 right X times, leaving the fixed-point result in p+1, p+2.
shr     LSR p+3
        ROR p+2
        ROR p+1
        DEX
        BNE shr
        RTS

; Low two bits describe the pair of hi-res dots: violet, green, white.
palette .byte 0, 1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 2, 3

; Apple II hi-res row addresses: $2000 + (y&7)*$400 + ((y>>3)&7)*$80 + (y>>6)*40.
rowlo .byte $00, $00, $00, $00, $00, $00, $00, $00, $80, $80, $80, $80, $80, $80, $80, $80
        .byte $00, $00, $00, $00, $00, $00, $00, $00, $80, $80, $80, $80, $80, $80, $80, $80
        .byte $00, $00, $00, $00, $00, $00, $00, $00, $80, $80, $80, $80, $80, $80, $80, $80
        .byte $00, $00, $00, $00, $00, $00, $00, $00, $80, $80, $80, $80, $80, $80, $80, $80
        .byte $28, $28, $28, $28, $28, $28, $28, $28, $A8, $A8, $A8, $A8, $A8, $A8, $A8, $A8
        .byte $28, $28, $28, $28, $28, $28, $28, $28, $A8, $A8, $A8, $A8, $A8, $A8, $A8, $A8
        .byte $28, $28, $28, $28, $28, $28, $28, $28, $A8, $A8, $A8, $A8, $A8, $A8, $A8, $A8
        .byte $28, $28, $28, $28, $28, $28, $28, $28, $A8, $A8, $A8, $A8, $A8, $A8, $A8, $A8
        .byte $50, $50, $50, $50, $50, $50, $50, $50, $D0, $D0, $D0, $D0, $D0, $D0, $D0, $D0
        .byte $50, $50, $50, $50, $50, $50, $50, $50, $D0, $D0, $D0, $D0, $D0, $D0, $D0, $D0
        .byte $50, $50, $50, $50, $50, $50, $50, $50, $D0, $D0, $D0, $D0, $D0, $D0, $D0, $D0
        .byte $50, $50, $50, $50, $50, $50, $50, $50, $D0, $D0, $D0, $D0, $D0, $D0, $D0, $D0
rowhi .byte $20, $24, $28, $2C, $30, $34, $38, $3C, $20, $24, $28, $2C, $30, $34, $38, $3C
        .byte $21, $25, $29, $2D, $31, $35, $39, $3D, $21, $25, $29, $2D, $31, $35, $39, $3D
        .byte $22, $26, $2A, $2E, $32, $36, $3A, $3E, $22, $26, $2A, $2E, $32, $36, $3A, $3E
        .byte $23, $27, $2B, $2F, $33, $37, $3B, $3F, $23, $27, $2B, $2F, $33, $37, $3B, $3F
        .byte $20, $24, $28, $2C, $30, $34, $38, $3C, $20, $24, $28, $2C, $30, $34, $38, $3C
        .byte $21, $25, $29, $2D, $31, $35, $39, $3D, $21, $25, $29, $2D, $31, $35, $39, $3D
        .byte $22, $26, $2A, $2E, $32, $36, $3A, $3E, $22, $26, $2A, $2E, $32, $36, $3A, $3E
        .byte $23, $27, $2B, $2F, $33, $37, $3B, $3F, $23, $27, $2B, $2F, $33, $37, $3B, $3F
        .byte $20, $24, $28, $2C, $30, $34, $38, $3C, $20, $24, $28, $2C, $30, $34, $38, $3C
        .byte $21, $25, $29, $2D, $31, $35, $39, $3D, $21, $25, $29, $2D, $31, $35, $39, $3D
        .byte $22, $26, $2A, $2E, $32, $36, $3A, $3E, $22, $26, $2A, $2E, $32, $36, $3A, $3E
        .byte $23, $27, $2B, $2F, $33, $37, $3B, $3F, $23, $27, $2B, $2F, $33, $37, $3B, $3F
