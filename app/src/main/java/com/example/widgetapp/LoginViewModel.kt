package com.example.widgetapp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.widgetapp.quiz.QuizAiSettings
import com.example.widgetapp.quiz.QuizAiSettingsStore
import com.example.widgetapp.quiz.QuizAiSettingsVerifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val apiKey: String = "",
    val baseUrl: String = QuizAiSettings.DEFAULT_BASE_URL,
    val model: String = QuizAiSettings.DEFAULT_MODEL,
    val isVerifying: Boolean = false,
    val errorMessage: String? = null,
    val isSignedIn: Boolean = false,
)

/** Handles credential entry and verifies them before persisting. */
class LoginViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = QuizAiSettingsStore(application)
    private val verifier = QuizAiSettingsVerifier()

    private val _uiState = MutableStateFlow(
        settingsStore.load().let { saved ->
            LoginUiState(apiKey = saved.apiKey, baseUrl = saved.resolvedBaseUrl, model = saved.resolvedModel)
        },
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onApiKeyChange(value: String) {
        _uiState.value = _uiState.value.copy(apiKey = value, errorMessage = null)
    }

    fun onBaseUrlChange(value: String) {
        _uiState.value = _uiState.value.copy(baseUrl = value, errorMessage = null)
    }

    fun onModelChange(value: String) {
        _uiState.value = _uiState.value.copy(model = value, errorMessage = null)
    }

    /** Returns true when the input failed local validation and the caller should show the message. */
    fun signIn() {
        val state = _uiState.value
        val settings = QuizAiSettings(
            apiKey = state.apiKey.trim(),
            baseUrl = state.baseUrl.trim(),
            model = state.model.trim(),
        )
        if (!settings.isUsable) {
            _uiState.value = state.copy(errorMessage = MISSING_KEY)
            return
        }
        if (!settings.resolvedBaseUrl.startsWith("http://") && !settings.resolvedBaseUrl.startsWith("https://")) {
            _uiState.value = state.copy(errorMessage = INVALID_BASE_URL)
            return
        }
        _uiState.value = state.copy(isVerifying = true, errorMessage = null)
        viewModelScope.launch {
            verifier.verify(settings)
                .onSuccess {
                    settingsStore.save(settings)
                    _uiState.value = settings.toUiState(isVerifying = false, isSignedIn = true)
                }
                .onFailure { error ->
                    _uiState.value = state.copy(
                        isVerifying = false,
                        errorMessage = error.message ?: UNKNOWN_ERROR,
                    )
                }
        }
    }

    fun consumeSignedIn() {
        _uiState.value = _uiState.value.copy(isSignedIn = false)
    }

    private fun QuizAiSettings.toUiState(isVerifying: Boolean, isSignedIn: Boolean) = LoginUiState(
        apiKey = apiKey,
        baseUrl = resolvedBaseUrl,
        model = resolvedModel,
        isVerifying = isVerifying,
        errorMessage = null,
        isSignedIn = isSignedIn,
    )

    private companion object {
        const val MISSING_KEY = "请填写 API Key"
        const val INVALID_BASE_URL = "Base URL 需要以 http:// 或 https:// 开头"
        const val UNKNOWN_ERROR = "连接失败，请检查密钥与地址后重试。"
    }
}
