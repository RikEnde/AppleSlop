// SPDX-License-Identifier: BSD-3-Clause
package appleiislop.desktop

import appleiislop.devkit.*
import java.nio.file.Files
import kotlin.test.*

class DevkitIntegrationTest {
    @Test fun hostTokensMatchTheApplesoftRom() {
        val source = "10 PRINT \"HELLO WORLD\":?2+3\n20 DATA 1,\"A:B\",PRINT:READ A$\n30 REM PRINT : TEST\n40 FOR I=1 TO 3:NEXT I\n50 HCOLOR=3:HTAB 4:END\n60 PRINT ATN(1),NOT 0:HLIN 1,2 AT 3\n70 G O T O 10\n"
        val machine = runHeadless(Roms.load(null, false), Options(diskInterface = false, typeText = source, screenshotFrames = 300)).machine
        val tokens = BasicTokeniser.tokenise(source)
        assertContentEquals(tokens, machine.ram.copyOfRange(0x801, 0x801 + tokens.size))
    }

    @Test fun sourcesBuildBootLoadAndRunWithoutBeingOverwritten() {
        val directory = Files.createTempDirectory("apple-devkit").toFile()
        try {
            for ((name, source, expected) in listOf(
                Triple("test.bas", "10 PRINT \"BASIC BUILD OK\"\n20 END", "BASIC BUILD OK"),
                Triple("test.asm", "* = \$6000\nLDX #0\nloop LDA message,X\nBEQ done\nORA #\$80\nJSR \$FDED\nINX\nBNE loop\ndone RTS\nmessage .text \"ASSEMBLY BUILD OK\",13,0", "ASSEMBLY BUILD OK")
            )) {
                val file = directory.resolve(name).apply { writeText(source) }
                val run = runHeadless(Roms.load(null), Options.parse(arrayOf("--run", file.path, "--frames", "600")))
                assertTrue(run.machine.textLines().any { expected in it }, run.machine.textLines().joinToString("\n"))
                assertEquals(source, file.readText())
                assertTrue(Floppy.open(file).built)
            }
        } finally { directory.deleteRecursively() }
    }

    @Test fun mandelbrotDrawsSymmetricallyAndReturnsToBasic() {
        val source = java.io.File(System.getProperty("appleiislop.romDirectory"))
            .parentFile.resolve("programs/mandelbrot.asm")
        val program = Devkit.build(source)
        val done = program.symbols.getValue("done")
        val wait = program.symbols.getValue("wait")
        val run = runHeadless(Roms.load(null), Options.parse(arrayOf(
            "--run", source.path, "--frames", "60000", "--break", done.toString(16))))
        assertEquals(done, run.breakpoint, "Rendering must finish within the cycle budget")
        val machine = run.machine
        assertTrue(machine.video.hires)
        assertFalse(machine.video.text)
        fun row(y: Int) = 0x2000 + (y % 8) * 1024 + (y / 8 % 8) * 128 + (y / 64) * 40
        for (y in 0 until 96) {
            assertContentEquals(machine.ram.copyOfRange(row(y), row(y) + 40),
                machine.ram.copyOfRange(row(191 - y), row(191 - y) + 40))
        }
        assertTrue(machine.ram.copyOfRange(0x2000, 0x4000).any { it != 0.toByte() })
        // The middle of the main cardioid is black; the corner is outside the set.
        assertEquals(0, machine.ram[row(95) + 28].toInt())
        assertTrue(machine.ram[row(0)].toInt() != 0)
        machine.step() // done clears keys typed during calculation
        assertEquals(wait, machine.cpu.programCounter)
        val sp = machine.cpu.stackPointer
        val caller = ((machine.bus.peek(0x100 + ((sp + 1) and 255)) or
            (machine.bus.peek(0x100 + ((sp + 2) and 255)) shl 8)) + 1) and 0xFFFF
        machine.keyboard.press(65)
        var steps = 0
        while (machine.cpu.programCounter != caller && steps++ < 10000) machine.step()
        assertEquals(caller, machine.cpu.programCounter)
        assertTrue(machine.video.text)
        assertContentEquals(machine.ram.copyOfRange(0x6820, 0x6840), machine.ram.copyOfRange(0x60, 0x80))
        val typist = appleiislop.apple2.Typist()
        typist.enqueue("PRINT 31415\n", delayFrames = 10)
        repeat(120) { typist.onFrame(machine); Emulator.runFrame(machine) }
        assertTrue(machine.textLines().any { it.trim() == "31415" }, machine.textLines().joinToString("\n"))
    }

    @Test fun commandBuildsMultipleFilesAndReportsErrors() {
        val directory = Files.createTempDirectory("apple-build").toFile()
        try {
            val basic = directory.resolve("demo.bas").apply { writeText("PRINT 42") }
            val asm = directory.resolve("code.asm").apply { writeText("* = \$6000\nstart RTS") }
            val output = directory.resolve("both.dsk")
            val reports = mutableListOf<String>()
            runDevkit(listOf("-o", output.path, "--symbols", basic.path, asm.path), reports::add)
            assertEquals(143360L, output.length())
            assertTrue(reports.any { "start" in it })
            assertFailsWith<IllegalArgumentException> { runDevkit(listOf("--name", "X", basic.path, asm.path)) }
            assertFailsWith<BuildError> { Devkit.build(basic, exec = "6000") }
            assertFailsWith<IllegalArgumentException> { Devkit.disk(listOf(Devkit.build(basic), Devkit.build(basic))) }
            runDevkit(listOf("--all", directory.path, "-o", directory.resolve("build").path)) {}
            assertTrue(directory.resolve("build/demo.dsk").isFile)
        } finally { directory.deleteRecursively() }
    }
}
