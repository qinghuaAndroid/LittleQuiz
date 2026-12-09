package com.example.widgetapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.widgetapp.databinding.ActivityLoginBinding
import com.example.widgetapp.quiz.QuizAiSettingsStore
import kotlinx.coroutines.launch

/**
 * Entry point of the app. It immediately forwards to [MainActivity] when credentials are
 * already stored, and only shows the form when the user still has to sign in.
 */
class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private val viewModel: LoginViewModel by lazy {
        ViewModelProvider(this)[LoginViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (QuizAiSettingsStore(this).load().isUsable) {
            goToQuiz()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.loginButton.setOnClickListener { viewModel.signIn() }
        binding.loginRetryButton.setOnClickListener { viewModel.signIn() }
        binding.apiKeyEdit.doAfterTextChanged { viewModel.onApiKeyChange(it?.toString().orEmpty()) }
        binding.baseUrlEdit.doAfterTextChanged { viewModel.onBaseUrlChange(it?.toString().orEmpty()) }
        binding.modelEdit.doAfterTextChanged { viewModel.onModelChange(it?.toString().orEmpty()) }
        observeState()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> render(state) }
            }
        }
    }

    private fun render(state: LoginUiState) = with(binding) {
        if (apiKeyEdit.text?.toString() != state.apiKey) {
            apiKeyEdit.setText(state.apiKey)
            apiKeyEdit.setSelection(state.apiKey.length)
        }
        if (baseUrlEdit.text?.toString() != state.baseUrl) baseUrlEdit.setText(state.baseUrl)
        if (modelEdit.text?.toString() != state.model) modelEdit.setText(state.model)

        loginButton.isEnabled = !state.isVerifying
        loginButton.text = getString(if (state.isVerifying) R.string.login_verifying else R.string.login_submit)
        loginErrorState.isVisible = state.errorMessage != null && !state.isVerifying
        loginErrorText.text = state.errorMessage.orEmpty()

        if (state.isSignedIn) {
            viewModel.consumeSignedIn()
            goToQuiz()
        }
    }

    private fun goToQuiz() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, LoginActivity::class.java)
    }
}