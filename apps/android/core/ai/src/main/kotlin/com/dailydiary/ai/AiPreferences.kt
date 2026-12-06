package com.dailydiary.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists user consent for whether on-device Gemma AI is enabled.
 * When disabled, the app never initializes LiteRT-LM and uses 0 MB of model RAM.
 */
interface AiPreferences {
    val isAiEnabled: Flow<Boolean>
    suspend fun isEnabledNow(): Boolean
    suspend fun setAiEnabled(enabled: Boolean)
}

/**
 * Lightweight in-memory/default store; replace backing field with EncryptedSharedPreferences or DataStore in app module.
 */
class InMemoryAiPreferences(initialEnabled: Boolean = true) : AiPreferences {
    private val _state = MutableStateFlow(initialEnabled)
    override val isAiEnabled: Flow<Boolean> = _state.asStateFlow()
    override suspend fun isEnabledNow(): Boolean = _state.value
    override suspend fun setAiEnabled(enabled: Boolean) {
        _state.value = enabled
    }
}
