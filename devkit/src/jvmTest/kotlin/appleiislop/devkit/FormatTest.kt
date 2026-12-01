// SPDX-License-Identifier: BSD-3-Clause
package appleiislop.devkit

import java.io.File
import kotlin.test.*

class FormatTest {
    @Test fun keywordsMatchRomTable() {
        val rom = File(System.getProperty("appleiislop.romDirectory"), "apple2plus.rom").readBytes()
        val encoded = BasicKeywords.all.flatMap { word -> word.mapIndexed { i, c -> (c.code or if (i == word.lastIndex) 0x80 else 0).toByte() } }.toByteArray()
        assertTrue((0..rom.size - encoded.size).any { start -> encoded.indices.all { rom[start + it] == encoded[it] } })
    }

    @Test fun multiListFileRoundTripsAndAllocationMatches() {
        val data = ByteArray(40000) { (it * 7).toByte() }
        val file = DosFile("LARGE", 0x1000, 0x1000, data, false)
        val disk = DosDiskWriter.write(listOf(file), ByteArray(143360))
        fun u(at: Int) = disk[at].toInt() and 255
        fun pointer(at: Int) = (u(at) * 16 + u(at + 1)) * 256
        val entry = (17 * 16 + 15) * 256 + 11 + 35
        var list = pointer(entry)
        val contents = mutableListOf<Byte>()
        val visited = mutableSetOf<Int>()
        while (list != 0) {
            assertTrue(visited.add(list))
            for (i in 0 until 122) {
                val address = pointer(list + 12 + i * 2)
                if (address == 0) break
                assertTrue(visited.add(address))
                contents += disk.copyOfRange(address, address + 256).toList()
            }
            list = pointer(list + 1)
        }
        assertContentEquals(file.image(), contents.take(file.image().size).toByteArray())
        assertEquals(2 + (file.image().size + 255) / 256, visited.size)
        for (address in visited) {
            val sector = address / 256
            val bit = sector % 16
            val bitmap = 17 * 4096 + 0x38 + sector / 16 * 4 + if (bit >= 8) 0 else 1
            assertEquals(0, u(bitmap) and (1 shl (bit % 8)))
        }
        assertFailsWith<IllegalArgumentException> { DosDiskWriter.write(List(4) { DosFile("LARGE$it", 0x1000, 0x1000, data, false) }, ByteArray(143360)) }
    }

    @Test fun tokeniserRejectsBadSourceAndSupportsAutomaticNumbers() {
        assertContentEquals(BasicTokeniser.tokenise("10 PRINT 1\n20 END"), BasicTokeniser.tokenise("PRINT 1\nEND"))
        for (source in listOf("20 END\n10 END", "64000 END", "10", "PRINT \"☃\"", "REM " + "X".repeat(240))) {
            assertFailsWith<SourceError>(source) { BasicTokeniser.tokenise(source) }
        }
    }
}
