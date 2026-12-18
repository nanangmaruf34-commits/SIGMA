package com.example.ui

import android.webkit.JsPromptResult
import android.webkit.JsResult
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val SIGMA_HOME_URL = "https://educraft95.blogspot.com/2026/12/sigma.html?m=1"

data class WebErrorState(
  val errorCode: Int,
  val description: String,
  val failingUrl: String,
)

sealed interface JsDialogState {
  val message: String

  data class Alert(
    override val message: String,
    val result: JsResult,
  ) : JsDialogState

  data class Confirm(
    override val message: String,
    val result: JsResult,
  ) : JsDialogState

  data class Prompt(
    override val message: String,
    val defaultValue: String,
    val result: JsPromptResult,
  ) : JsDialogState
}

data class SigmaUiState(
  val currentUrl: String = SIGMA_HOME_URL,
  val pageTitle: String = "SIGMA",
  val loadingProgress: Int = 0,
  val isLoading: Boolean = true,
  val hasInitialLoadFinished: Boolean = false,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isFullscreen: Boolean = false,
  val errorState: WebErrorState? = null,
  val jsDialogState: JsDialogState? = null,
)

class SigmaViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(SigmaUiState())
  val uiState: StateFlow<SigmaUiState> = _uiState.asStateFlow()

  fun onPageStarted(url: String?, canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { state ->
      state.copy(
        currentUrl = url ?: state.currentUrl,
        isLoading = true,
        errorState = null,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
      )
    }
  }

  fun onProgressChanged(progress: Int) {
    _uiState.update { state ->
      val initialDone = state.hasInitialLoadFinished || progress >= 85
      state.copy(
        loadingProgress = progress.coerceIn(0, 100),
        isLoading = progress < 100,
        hasInitialLoadFinished = initialDone,
      )
    }
  }

  fun onPageFinished(url: String?, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { state ->
      val cleanTitle = title?.takeIf { it.isNotBlank() && !it.startsWith("http") } ?: "SIGMA"
      state.copy(
        currentUrl = url ?: state.currentUrl,
        pageTitle = cleanTitle,
        loadingProgress = 100,
        isLoading = false,
        hasInitialLoadFinished = true,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
      )
    }
  }

  fun onReceivedTitle(title: String?) {
    val cleanTitle = title?.takeIf { it.isNotBlank() && !it.startsWith("http") } ?: return
    _uiState.update { it.copy(pageTitle = cleanTitle) }
  }

  fun onNavigationHistoryUpdated(canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
  }

  fun onMainFrameError(errorCode: Int, description: String, failingUrl: String) {
    _uiState.update { state ->
      state.copy(
        isLoading = false,
        hasInitialLoadFinished = true,
        errorState = WebErrorState(
          errorCode = errorCode,
          description = description,
          failingUrl = failingUrl,
        ),
      )
    }
  }

  fun clearError() {
    _uiState.update { it.copy(errorState = null, isLoading = true, loadingProgress = 10) }
  }

  fun toggleFullscreen(fullscreen: Boolean) {
    _uiState.update { it.copy(isFullscreen = fullscreen) }
  }

  fun showJsDialog(dialog: JsDialogState) {
    _uiState.update { it.copy(jsDialogState = dialog) }
  }

  fun dismissJsDialog(confirmed: Boolean, promptInput: String? = null) {
    val current = _uiState.value.jsDialogState ?: return
    when (current) {
      is JsDialogState.Alert -> current.result.confirm()
      is JsDialogState.Confirm -> if (confirmed) current.result.confirm() else current.result.cancel()
      is JsDialogState.Prompt -> {
        if (confirmed) current.result.confirm(promptInput ?: current.defaultValue)
        else current.result.cancel()
      }
    }
    _uiState.update { it.copy(jsDialogState = null) }
  }
}
