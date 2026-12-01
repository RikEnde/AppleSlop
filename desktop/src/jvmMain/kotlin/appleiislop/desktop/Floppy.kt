// SPDX-License-Identifier: BSD-3-Clause
package appleiislop.desktop

import appleiislop.apple2.Disk
import appleiislop.devkit.Devkit
import appleiislop.devkit.BuildError
import java.io.File
import java.io.IOException

/** A source-built disk has no backing image: never write disk changes over source text. */
class Floppy(val disk: Disk, val runCommand: String, val built: Boolean) {
    companion object {
        fun open(file: File): Floppy {
            if (file.extension.lowercase() !in Devkit.SOURCE_EXTENSIONS) return Floppy(DiskFile.load(file), "", false)
            try {
                val program = Devkit.build(file)
                return Floppy(Disk.parse(Devkit.disk(listOf(program)), Disk.SectorOrder.DOS), if (program.file.name == "HELLO") "" else program.file.runCommand, true)
            } catch (e: BuildError) { throw IOException(e.message, e) }
            catch (e: IllegalArgumentException) { throw IOException(e.message, e) }
        }
    }
}
