package com.fernandoyz.lottie.data.backup

import com.fernandoyz.lottie.data.dailylog.DailyLogEntity
import com.fernandoyz.lottie.data.history.MenstruationRecordEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Everything a copy carries (SECURITY §3): the two tables as stored, and the settings as key → value. */
data class BackupPayload(
    val records: List<MenstruationRecordEntity>,
    val logs: List<DailyLogEntity>,
    /** Values are Boolean, Int, Long, Float, Double, String or Set<String>, as in Preferences DataStore. */
    val settings: Map<String, Any>,
)

/** Wrong password, a damaged file or a file that is not a Lottie copy: they cannot be told apart on purpose. */
class BackupFormatException(cause: Throwable? = null) : Exception(cause)

enum class BackupPasswordError { TooShort, Mismatch }

/**
 * The `.lottie` file (SECURITY §3). Layout:
 * `"LOTTIE"` · format version (1 byte) · PBKDF2 iterations (Int) · salt (16) · IV (12) · AES-256-GCM ciphertext.
 * The header is authenticated as GCM associated data, so changing any byte of the file is detected.
 * The key comes from the password with PBKDF2-HMAC-SHA256; Lottie never stores the password.
 * Only Android's own crypto (javax.crypto) is used: no new dependency.
 */
object BackupCodec {

    const val MIN_PASSWORD_LENGTH = 8

    /** OWASP's recommendation for PBKDF2-HMAC-SHA256. */
    const val ITERATIONS = 600_000

    private val MAGIC = "LOTTIE".toByteArray(Charsets.US_ASCII)
    private const val FORMAT_VERSION: Byte = 1
    /**
     * 2 adds the journal title (DAILY_LOG §11); version 1 copies still import, without titles.
     * 3 adds the daily-log contraception flag (contraception S5); older copies import with it off.
     */
    private const val PAYLOAD_VERSION = 3
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private val HEADER_BYTES = MAGIC.size + 1 + Int.SIZE_BYTES + SALT_BYTES + IV_BYTES

    /** A crafted file must not make the phone derive a key for minutes. */
    private const val MAX_ITERATIONS = 5_000_000

    fun checkPassword(password: String, confirmation: String): BackupPasswordError? = when {
        password.length < MIN_PASSWORD_LENGTH -> BackupPasswordError.TooShort
        password != confirmation -> BackupPasswordError.Mismatch
        else -> null
    }

    fun encode(
        payload: BackupPayload,
        password: CharArray,
        random: SecureRandom = SecureRandom(),
        iterations: Int = ITERATIONS,
        /** Older layouts are only written by tests, to prove they still import. */
        payloadVersion: Int = PAYLOAD_VERSION,
    ): ByteArray {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_BYTES)
            .put(MAGIC).put(FORMAT_VERSION).putInt(iterations).put(salt).put(iv)
            .array()
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
            updateAAD(header)
        }
        return header + cipher.doFinal(write(payload, payloadVersion))
    }

    /** Throws [BackupFormatException] for a wrong password or anything that is not an intact Lottie copy. */
    fun decode(bytes: ByteArray, password: CharArray): BackupPayload {
        if (bytes.size < HEADER_BYTES + TAG_BITS / 8) throw BackupFormatException()
        val buffer = ByteBuffer.wrap(bytes)
        val magic = ByteArray(MAGIC.size).also(buffer::get)
        if (!magic.contentEquals(MAGIC) || buffer.get() != FORMAT_VERSION) throw BackupFormatException()
        val iterations = buffer.getInt()
        if (iterations !in 1..MAX_ITERATIONS) throw BackupFormatException()
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(TAG_BITS, iv))
                updateAAD(bytes, 0, HEADER_BYTES)
            }
            read(cipher.doFinal(bytes, HEADER_BYTES, bytes.size - HEADER_BYTES))
        } catch (e: GeneralSecurityException) {
            throw BackupFormatException(e)
        } catch (e: IOException) {
            throw BackupFormatException(e)
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException(e)
        }
    }

    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    // Payload: a versioned binary layout written with DataOutputStream; strings as length + UTF-8.

    private fun write(payload: BackupPayload, version: Int): ByteArray = ByteArrayOutputStream().also { bytes ->
        DataOutputStream(bytes).use { out ->
            out.writeInt(version)
            out.writeInt(payload.records.size)
            payload.records.forEach { record ->
                out.writeLong(record.id)
                out.writeLong(record.startEpochDay)
                out.writeNullableLong(record.endEpochDay)
            }
            out.writeInt(payload.logs.size)
            payload.logs.forEach { log ->
                out.writeLong(log.epochDay)
                out.writeNullableString(log.menstrualFlow)
                out.writeBoolean(log.clots)
                out.writeString(log.moods)
                out.writeString(log.symptoms)
                out.writeString(log.discharge)
                out.writeString(log.digestion)
                out.writeString(log.sex)
                out.writeNullableString(log.sexDrive)
                out.writeString(log.note)
                out.writeNullableString(log.pregnancyTest)
                out.writeNullableString(log.ovulationTest)
                out.writeInt(log.waterMl)
                out.writeNullableInt(log.weightTenthsKg)
                out.writeNullableInt(log.temperatureHundredthsC)
                out.writeNullableInt(log.moodLevel)
                out.writeNullableInt(log.energyLevel)
                if (version >= 2) out.writeNullableString(log.noteTitle)
                if (version >= 3) out.writeBoolean(log.contraception)
            }
            out.writeInt(payload.settings.size)
            payload.settings.forEach { (key, value) ->
                out.writeString(key)
                out.writeSetting(value)
            }
        }
    }.toByteArray()

    private fun read(bytes: ByteArray): BackupPayload = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
        val version = input.readInt()
        if (version !in 1..PAYLOAD_VERSION) throw BackupFormatException()
        val records = List(input.readCount()) {
            MenstruationRecordEntity(id = input.readLong(), startEpochDay = input.readLong(), endEpochDay = input.readNullableLong())
        }
        val logs = List(input.readCount()) {
            DailyLogEntity(
                epochDay = input.readLong(),
                menstrualFlow = input.readNullableString(),
                clots = input.readBoolean(),
                moods = input.readString(),
                symptoms = input.readString(),
                discharge = input.readString(),
                digestion = input.readString(),
                sex = input.readString(),
                sexDrive = input.readNullableString(),
                note = input.readString(),
                pregnancyTest = input.readNullableString(),
                ovulationTest = input.readNullableString(),
                waterMl = input.readInt(),
                weightTenthsKg = input.readNullableInt(),
                temperatureHundredthsC = input.readNullableInt(),
                moodLevel = input.readNullableInt(),
                energyLevel = input.readNullableInt(),
                noteTitle = if (version >= 2) input.readNullableString() else null,
                contraception = if (version >= 3) input.readBoolean() else false,
            )
        }
        val settings = (0 until input.readCount()).associate { input.readString() to input.readSetting() }
        if (input.read() != -1) throw BackupFormatException()
        BackupPayload(records, logs, settings)
    }

    private const val TYPE_BOOLEAN = 1
    private const val TYPE_INT = 2
    private const val TYPE_LONG = 3
    private const val TYPE_FLOAT = 4
    private const val TYPE_DOUBLE = 5
    private const val TYPE_STRING = 6
    private const val TYPE_STRING_SET = 7

    private fun DataOutputStream.writeSetting(value: Any) {
        when (value) {
            is Boolean -> { writeByte(TYPE_BOOLEAN); writeBoolean(value) }
            is Int -> { writeByte(TYPE_INT); writeInt(value) }
            is Long -> { writeByte(TYPE_LONG); writeLong(value) }
            is Float -> { writeByte(TYPE_FLOAT); writeFloat(value) }
            is Double -> { writeByte(TYPE_DOUBLE); writeDouble(value) }
            is String -> { writeByte(TYPE_STRING); writeString(value) }
            is Set<*> -> {
                writeByte(TYPE_STRING_SET)
                writeInt(value.size)
                value.forEach { writeString(it as String) }
            }
            else -> throw IllegalArgumentException("Unsupported setting type")
        }
    }

    private fun DataInputStream.readSetting(): Any = when (readByte().toInt()) {
        TYPE_BOOLEAN -> readBoolean()
        TYPE_INT -> readInt()
        TYPE_LONG -> readLong()
        TYPE_FLOAT -> readFloat()
        TYPE_DOUBLE -> readDouble()
        TYPE_STRING -> readString()
        TYPE_STRING_SET -> List(readCount()) { readString() }.toSet()
        else -> throw BackupFormatException()
    }

    /** Counts are checked so a damaged size cannot ask for a huge allocation. */
    private fun DataInputStream.readCount(): Int = readInt().also { if (it < 0 || it > available()) throw BackupFormatException() }

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readCount()
        return String(ByteArray(size).also(::readFully), Charsets.UTF_8)
    }

    private fun DataOutputStream.writeNullableString(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeString(value)
    }

    private fun DataInputStream.readNullableString(): String? = if (readBoolean()) readString() else null

    private fun DataOutputStream.writeNullableLong(value: Long?) {
        writeBoolean(value != null)
        if (value != null) writeLong(value)
    }

    private fun DataInputStream.readNullableLong(): Long? = if (readBoolean()) readLong() else null

    private fun DataOutputStream.writeNullableInt(value: Int?) {
        writeBoolean(value != null)
        if (value != null) writeInt(value)
    }

    private fun DataInputStream.readNullableInt(): Int? = if (readBoolean()) readInt() else null
}
