// SPDX-License-Identifier: BSD-3-Clause
package appleiislop.devkit

/** DOS type A or B file. Binary execution addresses are host metadata, not stored by DOS. */
class DosFile(val name: String, val load: Int, val exec: Int, val data: ByteArray, val isBasic: Boolean) {
    init {
        require(name.length in 1..MAX_NAME_LENGTH && name.first() in 'A'..'Z' && name.last() != ' ' &&
            name.all { it in 'A'..'Z' || it in '0'..'9' || it in " -.+" }) { "DOS names must start with a letter, contain uppercase letters, digits, spaces, - . +, and fit 30 characters" }
        require(load in 0..0xFFFF && exec in 0..0xFFFF && data.size in 1..0xFFFF && load + data.size <= 0x10000) { "Program does not fit in 6502 memory" }
    }
    fun image(): ByteArray = (if (isBasic) byteArrayOf() else word(load)) + word(data.size) + data
    val runCommand: String get() = if (isBasic) "RUN $name" else "BLOAD $name\nCALL $exec"
    companion object {
        const val MAX_NAME_LENGTH = 30
        private fun word(n: Int) = byteArrayOf(n.toByte(), (n shr 8).toByte())
        fun basic(name: String, data: ByteArray) = DosFile(name, BasicTokeniser.BASIC_START, BasicTokeniser.BASIC_START, data, true)
        fun machineCode(name: String, assembly: Assembly, exec: Int = assembly.start) = DosFile(name, assembly.start, exec, assembly.code, false)
    }
}
