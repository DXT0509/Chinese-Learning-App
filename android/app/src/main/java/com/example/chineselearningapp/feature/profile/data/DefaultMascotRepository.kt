package com.example.chineselearningapp.feature.profile.data

import com.example.chineselearningapp.core.datastore.AppPreferences
import com.example.chineselearningapp.domain.model.MascotCharacter
import com.example.chineselearningapp.domain.repository.MascotRepository
import com.example.chineselearningapp.domain.repository.SessionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
class DefaultMascotRepository @Inject constructor(
    private val appPreferences: AppPreferences,
    private val sessionRepository: SessionRepository,
) : MascotRepository {

    override val current: Flow<MascotCharacter> =
        appPreferences.selectedMascotId.map { MascotCharacter.fromWire(it) }

    override suspend fun select(character: MascotCharacter) {
        if (!character.isUnlocked) return
        appPreferences.setSelectedMascotId(character.name)
        try {
            sessionRepository.updateMascot(character.name)
            appPreferences.setPendingMascotSync(false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Save locally first; sync later when network is available.
            appPreferences.setPendingMascotSync(true)
        }
    }

    override suspend fun syncFromAccount(character: MascotCharacter) {
        if (appPreferences.pendingMascotSync.first()) {
            val flushed = flushPendingSync()
            if (flushed) return
        }
        appPreferences.setSelectedMascotId(character.name)
    }

    override suspend fun flushPendingSync(): Boolean {
        if (!appPreferences.pendingMascotSync.first()) return true
        val local = MascotCharacter.fromWire(appPreferences.selectedMascotId.first())
        return try {
            sessionRepository.updateMascot(local.name)
            appPreferences.setPendingMascotSync(false)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun clearLocal() {
        appPreferences.clearUserPreferences()
    }
}
