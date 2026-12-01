; COUT expects characters with bit 7 set on the Apple II.
cout = $FDED
* = $6000
start   LDX #0
loop    LDA message,X
        BEQ done
        ORA #$80
        JSR cout
        INX
        BNE loop
done    RTS
message .text "HELLO FROM ASSEMBLER", 13, 0
