package com.fernandoyz.lottie.data.history

import com.fernandoyz.lottie.data.repository.SetupRepository
import com.fernandoyz.lottie.domain.HistoryChange
import com.fernandoyz.lottie.domain.HistoryWrite
import com.fernandoyz.lottie.domain.HistoryValidation
import com.fernandoyz.lottie.domain.HistoryValidationError
import com.fernandoyz.lottie.domain.model.InitialSetup
import com.fernandoyz.lottie.domain.model.MenstruationRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Menstruation history stored in Room (ADR-001). Validates STAGE_2 §3 rules before every write.
 * Write failures are propagated to the caller.
 */
class HistoryRepository(
    private val dao: MenstruationRecordDao,
    private val setupRepository: SetupRepository,
) {

    /** All records, newest first. */
    val records: Flow<List<MenstruationRecord>> = dao.observeAll().map { list -> list.map { it.toDomain() } }.distinctUntilChanged()

    suspend fun getById(id: Long): MenstruationRecord? = dao.getById(id)?.toDomain()

    /**
     * Turns the onboarding dates into the first record (STAGE_2 §2); the end date is optional.
     * Runs once: the flag prevents re-creating it if the user deletes it later.
     */
    suspend fun seedInitialRecordIfNeeded() {
        if (setupRepository.isHistorySeeded()) return
        val setup = setupRepository.initialSetup.first() ?: return
        // An existing history means the record was already created before the flag was saved.
        if (dao.getAll().isEmpty()) {
            dao.insert(
                MenstruationRecordEntity(
                    startEpochDay = setup.lastMenstruationDate.toEpochDay(),
                    endEpochDay = setup.lastMenstruationEndDate?.toEpochDay(),
                ),
            )
        }
        setupRepository.markHistorySeeded()
    }

    /**
     * Saves the menstruations marked during the initial setup (STAGE_4 §4) and completes it.
     * The history is replaced: before the setup is completed, any stored row can only come from an
     * interrupted earlier attempt, so a retry never duplicates records.
     * [menstruations] are (start, end) pairs built with the calendar rules, so they never overlap.
     */
    suspend fun completeOnboarding(menstruations: List<Pair<LocalDate, LocalDate>>) {
        val latest = menstruations.maxByOrNull { it.first } ?: return
        dao.replaceAll(
            menstruations.map { (start, end) ->
                MenstruationRecordEntity(startEpochDay = start.toEpochDay(), endEpochDay = end.toEpochDay())
            },
        )
        setupRepository.save(InitialSetup(latest.first, latest.second))
        setupRepository.markHistorySeeded()
    }

    /** Returns the broken rule, or null when the record was stored. */
    suspend fun add(start: LocalDate, end: LocalDate?, today: LocalDate): HistoryValidationError? = addUndoable(start, end, today).error

    /** Like [add], also saying what changed so it can be undone (undo-snackbars S1). */
    suspend fun addUndoable(start: LocalDate, end: LocalDate?, today: LocalDate): HistoryWrite {
        HistoryValidation.validate(start, end, currentRecords(), today)?.let { return HistoryWrite(it, null) }
        val id = dao.insert(MenstruationRecordEntity(startEpochDay = start.toEpochDay(), endEpochDay = end?.toEpochDay()))
        return HistoryWrite(null, HistoryChange.Added(id))
    }

    /** Returns the broken rule, or null when the record was updated. */
    suspend fun update(id: Long, start: LocalDate, end: LocalDate?, today: LocalDate): HistoryValidationError? =
        updateUndoable(id, start, end, today).error

    /** Like [update], also saying what changed so it can be undone. */
    suspend fun updateUndoable(id: Long, start: LocalDate, end: LocalDate?, today: LocalDate): HistoryWrite {
        HistoryValidation.validate(start, end, currentRecords(), today, editingId = id)?.let { return HistoryWrite(it, null) }
        val before = dao.getById(id)?.toDomain()
        dao.update(MenstruationRecordEntity(id = id, startEpochDay = start.toEpochDay(), endEpochDay = end?.toEpochDay()))
        return HistoryWrite(null, before?.let(HistoryChange::Changed))
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    /** Like [delete], returning the deleted record so it can be undone; null if there was none. */
    suspend fun deleteUndoable(id: Long): HistoryChange? {
        val record = dao.getById(id)?.toDomain() ?: return null
        dao.deleteById(id)
        return HistoryChange.Deleted(record)
    }

    /**
     * "Deshacer" (undo-snackbars S1): puts the history back as it was before [change]. Returns the broken
     * rule, writing nothing, when the history changed since in a way that no longer allows it.
     */
    suspend fun undo(change: HistoryChange, today: LocalDate): HistoryValidationError? {
        when (change) {
            is HistoryChange.Added -> dao.deleteById(change.id)
            is HistoryChange.Changed -> {
                val before = change.before
                HistoryValidation.validate(before.startDate, before.endDate, currentRecords(), today, editingId = before.id)?.let { return it }
                dao.update(before.toEntity())
            }
            is HistoryChange.Deleted -> {
                val record = change.record
                HistoryValidation.validate(record.startDate, record.endDate, currentRecords(), today)?.let { return it }
                dao.insert(record.toEntity())
            }
        }
        return null
    }

    private suspend fun currentRecords(): List<MenstruationRecord> = dao.getAll().map { it.toDomain() }

    private fun MenstruationRecord.toEntity() =
        MenstruationRecordEntity(id = id, startEpochDay = startDate.toEpochDay(), endEpochDay = endDate?.toEpochDay())

    private fun MenstruationRecordEntity.toDomain() = MenstruationRecord(
        id = id,
        startDate = LocalDate.ofEpochDay(startEpochDay),
        endDate = endEpochDay?.let(LocalDate::ofEpochDay),
    )
}
