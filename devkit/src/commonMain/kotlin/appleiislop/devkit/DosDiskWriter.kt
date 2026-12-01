// SPDX-License-Identifier: BSD-3-Clause
package appleiislop.devkit

/** Fresh DOS-order 35-track disk; only DOS's three boot tracks are copied from the template.
 * Layout follows Beneath Apple DOS and https://ciderpress2.com/formatdoc/DOS-notes.html.
 */
object DosDiskWriter {
    fun write(files: List<DosFile>, boot: ByteArray): ByteArray {
        require(boot.size == 143360) { "DOS boot template must be 143360 bytes" }
        require(files.isNotEmpty()) { "No programs" }
        require(files.none { it.name == "HELLO" && !it.isBasic }) { "HELLO is reserved for the Applesoft startup program" }
        val programs = if (files.any { it.name == "HELLO" }) files else
            listOf(DosFile.basic("HELLO", BasicTokeniser.tokenise("10 PRINT \"DEVKIT DISK READY\"\n20 END"))) + files
        require(programs.size <= 105) { "Disk catalog is full" }
        require(programs.map { it.name }.distinct().size == programs.size) { "Duplicate DOS file names" }
        val disk = ByteArray(boot.size)
        boot.copyInto(disk, 0, 0, 3 * 4096)
        fun offset(track: Int, sector: Int) = (track * 16 + sector) * 256
        fun put(at: Int, value: Int) { disk[at] = value.toByte() }
        fun word(at: Int, value: Int) { put(at, value); put(at + 1, value shr 8) }
        fun pair(at: Int, sector: Int) { put(at, sector / 16); put(at + 1, sector % 16) }
        val vtoc = offset(17, 0)
        put(vtoc, 4); put(vtoc + 1, 17); put(vtoc + 2, 15); put(vtoc + 3, 3)
        put(vtoc + 6, 254); put(vtoc + 0x27, 122); put(vtoc + 0x30, 18); put(vtoc + 0x31, 1)
        put(vtoc + 0x34, 35); put(vtoc + 0x35, 16); word(vtoc + 0x36, 256)
        val free = (3 until 35).filter { it != 17 }.flatMap { t -> (0..15).map { t * 16 + it } }.toMutableList()
        for (t in 3 until 35) if (t != 17) { put(vtoc + 0x38 + t * 4, 255); put(vtoc + 0x39 + t * 4, 255) }
        fun allocate(): Int {
            require(free.isNotEmpty()) { "Disk is full" }
            val sector = free.removeAt(0)
            val bit = sector % 16
            val at = vtoc + 0x38 + sector / 16 * 4 + if (bit >= 8) 0 else 1
            put(at, disk[at].toInt() and (1 shl (bit % 8)).inv())
            return sector
        }
        for (s in 15 downTo 2) { put(offset(17, s) + 1, 17); put(offset(17, s) + 2, s - 1) }
        programs.forEachIndexed { index, file ->
            val bytes = file.image()
            val data = List((bytes.size + 255) / 256) { allocate() }
            val lists = List((data.size + 121) / 122) { allocate() }
            data.forEachIndexed { n, sector -> bytes.copyInto(disk, sector * 256, n * 256, minOf(bytes.size, (n + 1) * 256)) }
            lists.forEachIndexed { n, sector ->
                val base = sector * 256
                if (n + 1 < lists.size) pair(base + 1, lists[n + 1])
                word(base + 5, n * 122)
                data.drop(n * 122).take(122).forEachIndexed { j, d -> pair(base + 12 + j * 2, d) }
            }
            val entry = offset(17, 15 - index / 7) + 11 + index % 7 * 35
            pair(entry, lists.first()); put(entry + 2, if (file.isBasic) 2 else 4)
            file.name.padEnd(30).forEachIndexed { j, c -> put(entry + 3 + j, c.code or 0x80) }
            word(entry + 33, data.size + lists.size)
        }
        return disk
    }
}
