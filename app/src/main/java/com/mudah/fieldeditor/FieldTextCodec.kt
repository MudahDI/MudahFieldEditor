package com.mudah.fieldeditor

/**
 * FF7 PC field-dialog text codec.
 * Character bytes and control opcodes follow the PC reference implementation (touphScript).
 */
object FieldTextCodec {
    private const val END = 0xFF
    private const val RAW = '\u0000'

    // One slot per byte 0x00..0xDF. RAW marks bytes that must be emitted as tokens.
    private val normalChars = (
        " !\"#$%&'()*+,-./" +
        "0123456789:;<=>?" +
        "@ABCDEFGHIJKLMNO" +
        "PQRSTUVWXYZ[\\]^_" +
        "\u0060abcdefghijklmno" +
        "pqrstuvwxyz{|}~\u0000" +
        "ÄÁÇÉÑÖÜáàâäãåçéè" +
        "êëíìîïñóòôöõúùûü" +
        "⌘°¢£ÙÛ¶ß®©™´¨≠ÆØ" +
        "∞±≤≥¥µ∂ΣΠπ⌡ªºΩæø" +
        "¿¡¬√ƒ≈∆«»…\u0000ÀÃÕŒœ" +
        "–—“”‘’÷◊ÿŸ⁄¤‹›ﬁﬂ" +
        "■▪\u0000„‰ÂÊÁËÈíîïìÓÔ" +
        "\u0000Ò\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000\u0000"
    )

    private val specialChars = mapOf(
        0xE0 to "{CHOICE}", 0xE1 to "\t", 0xE2 to ", ",
        0xE3 to ".\"", 0xE4 to "…\"", 0xE7 to "\n", 0xE8 to "{NEW}\n",
        0xEA to "{CLOUD}", 0xEB to "{BARRET}", 0xEC to "{TIFA}",
        0xED to "{AERITH}", 0xEE to "{RED XIII}", 0xEF to "{YUFFIE}",
        0xF0 to "{CAIT SITH}", 0xF1 to "{VINCENT}", 0xF2 to "{CID}",
        0xF3 to "{PARTY #1}", 0xF4 to "{PARTY #2}", 0xF5 to "{PARTY #3}",
        0xF6 to "〇", 0xF7 to "△", 0xF8 to "☐", 0xF9 to "✕"
    )

    // FE-prefixed opcodes used by FF7 PC field text.
    private val controlCommands = mapOf(
        0xD2 to "GRAY", 0xD3 to "BLUE", 0xD4 to "RED", 0xD5 to "PURPLE",
        0xD6 to "GREEN", 0xD7 to "CYAN", 0xD8 to "YELLOW", 0xD9 to "WHITE",
        0xDA to "FLASH", 0xDB to "RAINBOW", 0xDC to "OK",
        0xDE to "MEM1", 0xE1 to "MEM2", 0xE9 to "MAX"
    )

    private val simpleCommands = buildMap<String, ByteArray> {
        put("CHOICE", byteArrayOf(0xE0.toByte()))
        put("TAB", byteArrayOf(0xE1.toByte()))
        put("NOTHING", byteArrayOf(0xAA.toByte()))
        put("NEW", byteArrayOf(0xE8.toByte()))
        put("NEW PAGE", byteArrayOf(0xE8.toByte()))
        put("CLOUD", byteArrayOf(0xEA.toByte()))
        put("BARRET", byteArrayOf(0xEB.toByte()))
        put("TIFA", byteArrayOf(0xEC.toByte()))
        put("AERITH", byteArrayOf(0xED.toByte()))
        put("AERIS", byteArrayOf(0xED.toByte()))
        put("RED XIII", byteArrayOf(0xEE.toByte()))
        put("YUFFIE", byteArrayOf(0xEF.toByte()))
        put("CAIT SITH", byteArrayOf(0xF0.toByte()))
        put("VINCENT", byteArrayOf(0xF1.toByte()))
        put("CID", byteArrayOf(0xF2.toByte()))
        put("PARTY #1", byteArrayOf(0xF3.toByte()))
        put("PARTY #2", byteArrayOf(0xF4.toByte()))
        put("PARTY #3", byteArrayOf(0xF5.toByte()))
        put("CIRCLE", byteArrayOf(0xF6.toByte()))
        put("TRIANGLE", byteArrayOf(0xF7.toByte()))
        put("SQUARE", byteArrayOf(0xF8.toByte()))
        put("CROSS", byteArrayOf(0xF9.toByte()))
        controlCommands.forEach { (code, name) ->
            put(name, byteArrayOf(0xFE.toByte(), code.toByte()))
        }
    }

    init {
        check(normalChars.length == 0xE0) { "Tabel karakter FF7 PC harus memiliki 224 slot." }
    }

    fun decode(bytes: ByteArray): String {
        val out = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val value = bytes[i].toInt() and 0xFF
            when {
                value == END -> break
                value < 0xE0 -> {
                    val c = normalChars[value]
                    if (c == RAW) {
                        out.append(if (value == 0xAA) "{NOTHING}" else "{%02X}".format(value))
                    } else {
                        if (c == '\\' || c == '{' || c == '}' || c == '#') out.append('\\')
                        out.append(c)
                    }
                    i++
                }
                value == 0xFE -> {
                    if (i + 1 >= bytes.size) {
                        out.append("{FE}")
                        i++
                    } else {
                        val code = bytes[i + 1].toInt() and 0xFF
                        when (code) {
                            0xDD -> {
                                if (i + 3 < bytes.size) {
                                    val frames = (bytes[i + 2].toInt() and 0xFF) or
                                        ((bytes[i + 3].toInt() and 0xFF) shl 8)
                                    out.append("{WAIT $frames}")
                                    i += 4
                                } else {
                                    out.append("{FE DD}")
                                    i += 2
                                }
                            }
                            0xE2 -> {
                                if (i + 5 < bytes.size) {
                                    val offset = (bytes[i + 2].toInt() and 0xFF) or
                                        ((bytes[i + 3].toInt() and 0xFF) shl 8)
                                    val length = (bytes[i + 4].toInt() and 0xFF) or
                                        ((bytes[i + 5].toInt() and 0xFF) shl 8)
                                    out.append("{STR %04X %04X}".format(offset, length))
                                    i += 6
                                } else {
                                    out.append("{FE E2}")
                                    i += 2
                                }
                            }
                            else -> {
                                val label = controlCommands[code]
                                out.append(label?.let { "{$it}" } ?: "{FE %02X}".format(code))
                                i += 2
                            }
                        }
                    }
                }
                else -> {
                    out.append(specialChars[value] ?: "{%02X}".format(value))
                    i++
                }
            }
        }
        return out.toString()
    }

    fun encode(text: String): ByteArray {
        val output = ArrayList<Byte>()
        var i = 0
        while (i < text.length) {
            val c = text[i]

            if (c == '\\') {
                require(i + 1 < text.length) { "Karakter escape berada di akhir teks." }
                val escaped = text[i + 1]
                require(escaped == '\\' || escaped == '{' || escaped == '}' || escaped == '#') {
                    "Escape tidak dikenal: \\$escaped"
                }
                val index = normalChars.indexOf(escaped)
                require(index >= 0 && normalChars[index] != RAW) {
                    "Karakter tidak tersedia di font FF7 PC: $escaped"
                }
                output.add(index.toByte())
                i += 2
                continue
            }

            if (c == '{') {
                val end = text.indexOf('}', i + 1)
                require(end >= 0) { "Kurung perintah tidak ditutup." }
                val command = text.substring(i + 1, end).trim()
                val normalized = command.uppercase(java.util.Locale.ROOT)
                val rawSingle = Regex("^[0-9A-F]{2}$").matchEntire(normalized)
                val rawPair = Regex("^FE\\s+([0-9A-F]{2})$").matchEntire(normalized)
                when {
                    rawSingle != null -> {
                        val value = normalized.toInt(16)
                        require(value != END && value != 0xFE) {
                            if (value == END) {
                                "0xFF adalah terminator dan tidak boleh berada di tengah teks."
                            } else {
                                "0xFE harus disertai byte opcode; gunakan format {FE XX}."
                            }
                        }
                        output.add(value.toByte())
                    }
                    rawPair != null -> {
                        output.add(0xFE.toByte())
                        output.add(rawPair.groupValues[1].toInt(16).toByte())
                    }
                    normalized.startsWith("WAIT ") -> {
                        val frames = normalized.removePrefix("WAIT ").trim().toIntOrNull()
                            ?: throw IllegalArgumentException("Format WAIT tidak valid.")
                        require(frames in 0..65535) { "Nilai WAIT harus 0 sampai 65535." }
                        output.add(0xFE.toByte())
                        output.add(0xDD.toByte())
                        output.add((frames and 0xFF).toByte())
                        output.add(((frames shr 8) and 0xFF).toByte())
                    }
                    normalized.startsWith("MEM3 ") || normalized.startsWith("STR ") -> {
                        val match = Regex("^(MEM3|STR)\\s+([0-9A-F]{1,4})\\s+([0-9A-F]{1,4})$")
                            .matchEntire(normalized)
                            ?: throw IllegalArgumentException("Format MEM3 harus: MEM3 OOOO LLLL.")
                        val offset = match.groupValues[2].toInt(16)
                        val length = match.groupValues[3].toInt(16)
                        require(offset in 0..65535 && length in 0..65535) {
                            "Nilai MEM3 harus 0000 sampai FFFF."
                        }
                        output.add(0xFE.toByte())
                        output.add(0xE2.toByte())
                        output.add((offset and 0xFF).toByte())
                        output.add(((offset shr 8) and 0xFF).toByte())
                        output.add((length and 0xFF).toByte())
                        output.add(((length shr 8) and 0xFF).toByte())
                    }
                    simpleCommands.containsKey(normalized) -> {
                        if (normalized == "NEW" || normalized == "NEW PAGE") {
                            require(end + 1 < text.length && text[end + 1] == '\n') {
                                "{NEW} harus langsung diikuti baris baru."
                            }
                        }
                        output.addAll(simpleCommands.getValue(normalized).toList())
                    }
                    else -> throw IllegalArgumentException("Perintah FF7 PC tidak dikenal: {$command}")
                }
                i = end + 1
                if ((normalized == "NEW" || normalized == "NEW PAGE") &&
                    i < text.length && text[i] == '\n'
                ) {
                    i++
                }
                continue
            }

            when {
                text.startsWith("…\"", i) -> {
                    output.add(0xE4.toByte())
                    i += 2
                }
                text.startsWith(".\"", i) -> {
                    output.add(0xE3.toByte())
                    i += 2
                }
                text.startsWith(", ", i) -> {
                    output.add(0xE2.toByte())
                    i += 2
                }
                else -> {
                    when (c) {
                        '\t' -> output.add(0xE1.toByte())
                        '\n' -> output.add(0xE7.toByte())
                        '〇' -> output.add(0xF6.toByte())
                        '△' -> output.add(0xF7.toByte())
                        '☐' -> output.add(0xF8.toByte())
                        '✕' -> output.add(0xF9.toByte())
                        else -> {
                            val index = normalChars.indexOf(c)
                            require(index >= 0 && normalChars[index] != RAW) {
                                "Karakter tidak didukung font FF7 PC: '$c'."
                            }
                            output.add(index.toByte())
                        }
                    }
                    i++
                }
            }
        }
        output.add(END.toByte())
        return output.toByteArray()
    }
}
