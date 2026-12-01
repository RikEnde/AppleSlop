// SPDX-License-Identifier: BSD-3-Clause
package appleiislop.devkit

/** Uppercase ASCII source, with letters normalised to capitals; source files can include ASCII punctuation absent from the keyboard. */
internal object AppleText {
    fun code(c: Char): Int? = when {
        c == '\t' -> 32
        c in ' '..'~' -> c.uppercaseChar().code.takeIf { it <= 0x7F }
        else -> null
    }
    fun encode(text: String, line: Int): String = text.map {
        (code(it) ?: throw SourceError(line, "Unsupported character '$it'")).toChar()
    }.joinToString("")
}

/** Applesoft's ROM keyword order, tokens $80 through $EA. */
internal object BasicKeywords {
    val all = ("END|FOR|NEXT|DATA|INPUT|DEL|DIM|READ|GR|TEXT|PR#|IN#|CALL|PLOT|HLIN|VLIN|" +
        "HGR2|HGR|HCOLOR=|HPLOT|DRAW|XDRAW|HTAB|HOME|ROT=|SCALE=|SHLOAD|TRACE|NOTRACE|NORMAL|INVERSE|FLASH|" +
        "COLOR=|POP|VTAB|HIMEM:|LOMEM:|ONERR|RESUME|RECALL|STORE|SPEED=|LET|GOTO|RUN|IF|RESTORE|&|GOSUB|RETURN|REM|" +
        "STOP|ON|WAIT|LOAD|SAVE|DEF|POKE|PRINT|CONT|LIST|CLEAR|GET|NEW|TAB(|TO|FN|SPC(|THEN|AT|NOT|STEP|" +
        "+|-|*|/|^|AND|OR|>|=|<|SGN|INT|ABS|USR|FRE|SCRN(|PDL|POS|SQR|RND|LOG|EXP|COS|SIN|TAN|ATN|PEEK|LEN|STR$|VAL|ASC|CHR$|LEFT$|RIGHT$|MID$").split('|')
}

/** Linked Applesoft lines at $0801, ready for DOS's length-prefixed type-A files. */
object BasicTokeniser {
    const val BASIC_START = 0x0801
    const val MAX_LINE_NUMBER = 63999
    fun tokenise(source: String): ByteArray {
        val bytes = mutableListOf<Byte>()
        var previous = -1
        source.lines().forEachIndexed { index, raw ->
            val line = index + 1
            val text = AppleText.encode(raw, line).trim()
            if (text.isEmpty()) return@forEachIndexed
            var end = 0
            while (end < text.length && (text[end].isDigit() || text[end] == ' ')) end++
            val digits = text.take(end).replace(" ", "")
            val number = if (digits.isEmpty()) (if (previous < 0) 10 else previous + 10)
                else digits.toIntOrNull() ?: throw SourceError(line, "Invalid line number")
            if (number !in 0..MAX_LINE_NUMBER || number <= previous) throw SourceError(line, "Line numbers must increase, from 0 to $MAX_LINE_NUMBER")
            val body = text.substring(end)
            if (body.isEmpty()) throw SourceError(line, "Empty numbered line deletes a line")
            if (text.length > 239) throw SourceError(line, "Source line exceeds the Applesoft input buffer (239 characters)")
            val tokens = tokeniseLine(body)
            val next = BASIC_START + bytes.size + tokens.size + 5
            if (next + 2 > 0x9600) throw SourceError(line, "Program exceeds memory available below DOS")
            bytes += next.toByte(); bytes += (next shr 8).toByte()
            bytes += number.toByte(); bytes += (number shr 8).toByte()
            bytes += tokens; bytes += 0
            previous = number
        }
        bytes += 0; bytes += 0
        return bytes.toByteArray()
    }

    private fun tokeniseLine(text: String): List<Byte> {
        val out = mutableListOf<Byte>()
        var i = 0
        var data = false
        while (i < text.length) {
            val c = text[i]
            if (c == '"') {
                out += text[i++].code.toByte()
                while (i < text.length && text[i] != '"') out += text[i++].code.toByte()
                if (i < text.length) out += text[i++].code.toByte()
            } else if (data) {
                out += c.code.toByte(); i++
                if (c == ':') data = false
            } else if (c == ' ') i++
            else {
                // Applesoft ignores spaces while matching keywords. ATN must win over AT.
                val match = BasicKeywords.all.withIndex().mapNotNull { (token, word) ->
                    var end = i
                    for (char in word) {
                        while (end < text.length && text[end] == ' ') end++
                        if (end >= text.length || text[end++] != char) return@mapNotNull null
                    }
                    Triple(token, end, word.length)
                }.maxByOrNull { it.third }
                val token = match?.first ?: -1
                when {
                    c == '?' -> { out += 0xBA.toByte(); i++ }
                    token >= 0 -> {
                        out += (0x80 + token).toByte(); i = match!!.second
                        if (token == 3) data = true
                        if (token == 0x32) {
                            while (i < text.length) out += text[i++].code.toByte()
                        }
                    }
                    else -> { out += c.code.toByte(); i++ }
                }
            }
        }
        return out
    }
}
