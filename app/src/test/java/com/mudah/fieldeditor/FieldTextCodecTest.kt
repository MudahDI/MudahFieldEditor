package com.mudah.fieldeditor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FieldTextCodecTest {
    @Test
    fun pcControlOpcodesUsePcMappings() {
        assertArrayEquals(byteArrayOf(0xFE.toByte(), 0xD2.toByte(), 0xFF.toByte()), FieldTextCodec.encode("{GRAY}"))
        assertArrayEquals(byteArrayOf(0xFE.toByte(), 0xDC.toByte(), 0xFF.toByte()), FieldTextCodec.encode("{OK}"))
        assertArrayEquals(byteArrayOf(0xFE.toByte(), 0xDD.toByte(), 0x2A, 0x00, 0xFF.toByte()), FieldTextCodec.encode("{WAIT 42}"))
        assertArrayEquals(byteArrayOf(0xFE.toByte(), 0xDE.toByte(), 0xFF.toByte()), FieldTextCodec.encode("{MEM1}"))
        assertArrayEquals(byteArrayOf(0xFE.toByte(), 0xE1.toByte(), 0xFF.toByte()), FieldTextCodec.encode("{MEM2}"))
        assertArrayEquals(
            byteArrayOf(0xFE.toByte(), 0xE2.toByte(), 0x34, 0x12, 0x08, 0x00, 0xFF.toByte()),
            FieldTextCodec.encode("{MEM3 1234 0008}")
        )
        assertArrayEquals(byteArrayOf(0xFE.toByte(), 0xE9.toByte(), 0xFF.toByte()), FieldTextCodec.encode("{MAX}"))
    }

    @Test
    fun pcCharacterMapAndReservedBytesRoundTrip() {
        val encoded = byteArrayOf(
            0x80.toByte(), 0x84.toByte(), 0xC7.toByte(), 0xCA.toByte(), 0xD1.toByte(),
            0x5F, 0xAA.toByte(), 0xC2.toByte(), 0xD0.toByte(), 0xD2.toByte(), 0xDF.toByte(),
            0xE5.toByte(), 0xE6.toByte(), 0xE9.toByte(), 0xFA.toByte(), 0xFD.toByte(), 0xFF.toByte()
        )
        assertArrayEquals(encoded, FieldTextCodec.encode(FieldTextCodec.decode(encoded)))
    }

    @Test
    fun specialPunctuationAndNewPageRoundTrip() {
        val text = ", .\"…\"{NEW}\n"
        assertArrayEquals(
            byteArrayOf(0xE2.toByte(), 0xE3.toByte(), 0xE4.toByte(), 0xE8.toByte(), 0xFF.toByte()),
            FieldTextCodec.encode(text)
        )
        assertEquals(text, FieldTextCodec.decode(FieldTextCodec.encode(text)))
    }

    @Test
    fun escapedBracesHashAndBackslashRoundTrip() {
        val text = "\\{literal\\} \\\\ \\#"
        assertEquals(text, FieldTextCodec.decode(FieldTextCodec.encode(text)))
    }

    @Test
    fun commandNamesAreCaseInsensitive() {
        assertArrayEquals(FieldTextCodec.encode("{GRAY}{WAIT 5}"), FieldTextCodec.encode("{gray}{wait 5}"))
    }

    @Test
    fun unknownOrNonPcCommandsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { FieldTextCodec.encode("{CONTOH}") }
        assertThrows(IllegalArgumentException::class.java) { FieldTextCodec.encode("{NUM}") }
        assertThrows(IllegalArgumentException::class.java) { FieldTextCodec.encode("{POS cm}") }
        assertThrows(IllegalArgumentException::class.java) { FieldTextCodec.encode("{FF}") }
        assertThrows(IllegalArgumentException::class.java) { FieldTextCodec.encode("{FE}") }
        assertArrayEquals(
            byteArrayOf(0xFE.toByte(), 0xDF.toByte(), 0xFF.toByte()),
            FieldTextCodec.encode(FieldTextCodec.decode(byteArrayOf(0xFE.toByte(), 0xDF.toByte(), 0xFF.toByte())))
        )
    }

    @Test
    fun newPageAllowsCommentsUntilTheNextLine() {
        val encoded = FieldTextCodec.encode("{NEW} catatan internal\nLanjutan")
        assertEquals("{NEW}\nLanjutan", FieldTextCodec.decode(encoded))
    }

    @Test
    fun newPageMustEventuallyEndAtANewline() {
        assertThrows(IllegalArgumentException::class.java) { FieldTextCodec.encode("{NEW}lanjut") }
    }

    @Test
    fun windowDirectivesAndChoiceLayoutChangesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            FieldTextCodec.encode("#xwlt 10 150 75 1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            FieldTextCodec.encode("#o 1 2")
        }
        assertThrows(IllegalArgumentException::class.java) {
            FieldTextCodec.encode("#s 10")
        }
        assertThrows(IllegalArgumentException::class.java) {
            FieldTextCodec.validateChoiceLayout("{CHOICE}\nPilihan A", "Judul\n{CHOICE}\nPilihan A", "TEXT000")
        }
    }

    @Test
    fun crlfTextIsNormalized() {
        assertEquals("Baris satu\nBaris dua", FieldTextCodec.decode(FieldTextCodec.encode("Baris satu\r\nBaris dua")))
    }

    @Test
    fun duplicateGlyphBytesRemainByteExact() {
        val original = byteArrayOf(
            0xC7.toByte(), 0xCA.toByte(), 0xCB.toByte(), 0xCC.toByte(), 0xCD.toByte(), 0xFF.toByte()
        )
        assertEquals("{C7}{CA}{CB}{CC}{CD}", FieldTextCodec.decode(original))
        assertArrayEquals(original, FieldTextCodec.encode(FieldTextCodec.decode(original)))
    }

    @Test
    fun choiceLineNumbersResetAfterNewPage() {
        FieldTextCodec.validateChoiceLayout(
            "{CHOICE}\nTeks halaman pertama\n{NEW}\n{CHOICE}\nPilihan",
            "{CHOICE}\nTeks halaman pertama\nBaris tambahan\n{NEW}\n{CHOICE}\nPilihan",
            "TEXT000"
        )
    }

    @Test
    fun everySingleByteCharacterRoundTrips() {
        for (value in 0x00..0xFD) {
            val original = byteArrayOf(value.toByte(), 0xFF.toByte())
            assertArrayEquals(
                "Single byte 0x%02X".format(value),
                original,
                FieldTextCodec.encode(FieldTextCodec.decode(original))
            )
        }
    }

    @Test
    fun everyFeOpcodeByteRoundTrips() {
        for (code in 0x00..0xFF) {
            val original = byteArrayOf(0xFE.toByte(), code.toByte(), 0xFF.toByte())
            assertArrayEquals(
                "FE opcode 0x%02X".format(code),
                original,
                FieldTextCodec.encode(FieldTextCodec.decode(original))
            )
        }
    }

}
