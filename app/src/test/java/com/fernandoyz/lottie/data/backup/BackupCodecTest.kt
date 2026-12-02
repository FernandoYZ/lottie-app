package com.fernandoyz.lottie.data.backup

import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** SECURITY §3. Synthetic data only; never real user data. */
class BackupCodecTest {

    // Few iterations keep the test fast; the count travels in the file, so decoding reads it back.
    private val iterations = 1_000
    private val password = "correcta-1".toCharArray()

    private val payload = BackupPayload(
        records = listOf(
            MenstruationRecordEntity(id = 4, startEpochDay = 20_600, endEpochDay = 20_604),
            MenstruationRecordEntity(id = 9, startEpochDay = 20_630, endEpochDay = null),
        ),
        logs = listOf(
            DailyLogEntity(
                epochDay = 20_601, menstrualFlow = "Heavy", clots = true, moods = "Calm,Sad", symptoms = "Cramps",
                discharge = "", digestion = "Nausea", sex = "", sexDrive = null, note = "Nota con tildes: día ñandú 🌙",
                pregnancyTest = "Negative", ovulationTest = null, waterMl = 1250, weightTenthsKg = 654,
                temperatureHundredthsC = null, moodLevel = 2, energyLevel = null, noteTitle = "Título del día",
                contraception = true,
            ),
        ),
        settings = mapOf(
            "onboarding_completed" to true,
            "usual_cycle_length_days" to 30,
            "last_menstruation_epoch_day" to 20_600L,
            "reminder_text_Pill" to "Tómala",
            "prediction_excluded_record_ids" to setOf("4"),
            "some_float" to 1.5f,
            "some_double" to 2.25,
        ),
    )

    private fun encode(p: BackupPayload = payload, pass: CharArray = password) = BackupCodec.encode(p, pass, iterations = iterations)

    @Test
    fun `a copy decodes back to the same data`() {
        assertEquals(payload, BackupCodec.decode(encode(), password))
    }

    @Test
    fun `the wrong password cannot read the copy`() {
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(encode(), "incorrecta".toCharArray()) }
    }

    @Test
    fun `a file that is not a copy is rejected`() {
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(ByteArray(0), password) }
        assertThrows(BackupFormatException::class.java) { BackupCodec.decode("hola, no soy una copia".toByteArray(), password) }
    }

    @Test
    fun `a changed byte is detected`() {
        val bytes = encode()
        bytes[bytes.size - 5] = (bytes[bytes.size - 5] + 1).toByte()

        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(bytes, password) }
    }

    @Test
    fun `a changed header is detected`() {
        val bytes = encode()
        // The salt starts after magic (6), version (1) and iterations (4).
        bytes[12] = (bytes[12] + 1).toByte()

        assertThrows(BackupFormatException::class.java) { BackupCodec.decode(bytes, password) }
    }

    @Test
    fun `nothing is readable in the file and every export differs`() {
        val first = encode()
        val text = String(first, Charsets.ISO_8859_1)

        assertFalse(text.contains("Nota"))
        assertFalse(text.contains("Heavy"))
        assertFalse(first.contentEquals(encode()))
    }

    @Test
    fun `the password needs 8 characters and the same confirmation`() {
        assertEquals(BackupPasswordError.TooShort, BackupCodec.checkPassword("1234567", "1234567"))
        assertEquals(BackupPasswordError.Mismatch, BackupCodec.checkPassword("12345678", "12345679"))
        assertNull(BackupCodec.checkPassword("12345678", "12345678"))
    }

    @Test
    fun `copies exported before the journal title still import`() {
        val old = BackupCodec.encode(payload, password, iterations = iterations, payloadVersion = 1)

        val decoded = BackupCodec.decode(old, password)

        assertEquals(payload.logs.map { it.copy(noteTitle = null, contraception = false) }, decoded.logs)
        assertEquals(payload.records, decoded.records)
    }

    // contraception S5: payload v3 carries the daily-log flag; v2 copies import with it off.
    @Test
    fun `copies exported before contraception still import with the flag off`() {
        val old = BackupCodec.encode(payload, password, iterations = iterations, payloadVersion = 2)

        val decoded = BackupCodec.decode(old, password)

        assertEquals(payload.logs.map { it.copy(contraception = false) }, decoded.logs)
        assertEquals(payload.records, decoded.records)
        assertEquals(payload.settings, decoded.settings)
    }

    @Test
    fun `a new copy keeps the contraception flag`() {
        assertTrue(BackupCodec.decode(encode(), password).logs.single().contraception)
    }
}
