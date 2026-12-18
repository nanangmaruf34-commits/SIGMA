package com.example.ui

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SigmaScreen(
  modifier: Modifier = Modifier,
  viewModel: SigmaViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var customVideoView by remember { mutableStateOf<View?>(null) }
  var customVideoCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
  var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

  val fileChooserLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
      pendingFileCallback?.onReceiveValue(uris.toTypedArray())
      pendingFileCallback = null
    }

  val downloadStartedMsg = stringResource(R.string.download_started)
  val downloadFailedMsg = stringResource(R.string.download_failed)
  val externalAppErrorMsg = stringResource(R.string.external_app_error)

  val showSnackbar: (String) -> Unit = remember(coroutineScope, snackbarHostState) {
    { message -> coroutineScope.launch { snackbarHostState.showSnackbar(message) } }
  }

  // Handle hardware back button gracefully
  BackHandler(
    enabled =
      customVideoView != null || uiState.jsDialogState != null || uiState.canGoBack,
  ) {
    when {
      customVideoView != null -> {
        customVideoCallback?.onCustomViewHidden()
        customVideoView = null
        customVideoCallback = null
      }
      uiState.jsDialogState != null -> {
        viewModel.dismissJsDialog(confirmed = false)
      }
      webViewRef?.canGoBack() == true -> {
        webViewRef?.goBack()
      }
    }
  }

  // Pause/resume WebView with lifecycle
  DisposableEffect(lifecycleOwner, webViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
        Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      pendingFileCallback?.onReceiveValue(null)
      pendingFileCallback = null
      webViewRef?.apply {
        stopLoading()
        destroy()
      }
      webViewRef = null
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      AnimatedVisibility(
        visible = !uiState.isFullscreen && customVideoView == null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
      ) {
        Column {
          TopAppBar(
            title = {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Image(
                  painter = painterResource(R.drawable.sigma_app_icon_1797601050521),
                  contentDescription = stringResource(R.string.sigma_emblem_cd),
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier
                      .size(32.dp)
                      .clip(RoundedCornerShape(8.dp)),
                )
                Column(modifier = Modifier.weight(1f, fill = false)) {
                  Text(
                    text = uiState.pageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val hostLabel =
                    remember(uiState.currentUrl) {
                      runCatching { uiState.currentUrl.toUri().host }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: "educraft95.blogspot.com"
                    }
                  Text(
                    text = hostLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            },
            navigationIcon = {
              if (uiState.canGoBack) {
                IconButton(
                  onClick = { webViewRef?.goBack() },
                  modifier = Modifier.testTag("back_button"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
            },
            actions = {
              IconButton(
                onClick = {
                  if (uiState.isLoading) {
                    webViewRef?.stopLoading()
                  } else {
                    viewModel.clearError()
                    webViewRef?.reload()
                  }
                },
                modifier = Modifier.testTag("refresh_button"),
              ) {
                Icon(
                  imageVector =
                    if (uiState.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                  contentDescription = stringResource(R.string.action_refresh),
                  modifier = Modifier.size(22.dp),
                )
              }

              Box {
                IconButton(
                  onClick = { showOverflowMenu = true },
                  modifier = Modifier.testTag("more_options_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.action_more_options),
                    modifier = Modifier.size(22.dp),
                  )
                }

                DropdownMenu(
                  expanded = showOverflowMenu,
                  onDismissRequest = { showOverflowMenu = false },
                ) {
                  if (uiState.canGoForward) {
                    DropdownMenuItem(
                      text = { Text(stringResource(R.string.action_forward)) },
                      leadingIcon = {
                        Icon(
                          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                          contentDescription = null,
                        )
                      },
                      onClick = {
                        showOverflowMenu = false
                        webViewRef?.goForward()
                      },
                      modifier = Modifier.testTag("forward_menu_item"),
                    )
                  }
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_home)) },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                      )
                    },
                    onClick = {
                      showOverflowMenu = false
                      viewModel.clearError()
                      webViewRef?.loadUrl(SIGMA_HOME_URL)
                    },
                    modifier = Modifier.testTag("home_menu_item"),
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_fullscreen)) },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = null,
                      )
                    },
                    onClick = {
                      showOverflowMenu = false
                      viewModel.toggleFullscreen(true)
                    },
                    modifier = Modifier.testTag("fullscreen_menu_item"),
                  )
                  HorizontalDivider()
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_share)) },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                      )
                    },
                    onClick = {
                      showOverflowMenu = false
                      shareUrl(context, uiState.currentUrl, uiState.pageTitle)
                    },
                    modifier = Modifier.testTag("share_menu_item"),
                  )
                  DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_open_browser)) },
                    leadingIcon = {
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                      )
                    },
                    onClick = {
                      showOverflowMenu = false
                      openExternalUri(
                        context = context,
                        uri = uiState.currentUrl.toUri(),
                        onError = { showSnackbar(externalAppErrorMsg) },
                      )
                    },
                    modifier = Modifier.testTag("open_browser_menu_item"),
                  )
                }
              }
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
              ),
          )
          if (uiState.isLoading && uiState.loadingProgress in 1..99) {
            LinearProgressIndicator(
              progress = { uiState.loadingProgress / 100f },
              modifier = Modifier.fillMaxWidth().height(2.5.dp),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding),
    ) {
      // Main WebView
      SigmaWebViewHost(
        initialUrl = SIGMA_HOME_URL,
        onWebViewCreated = { webViewRef = it },
        onPageStarted = viewModel::onPageStarted,
        onPageFinished = viewModel::onPageFinished,
        onProgressChanged = viewModel::onProgressChanged,
        onReceivedTitle = viewModel::onReceivedTitle,
        onNavigationHistoryUpdated = viewModel::onNavigationHistoryUpdated,
        onMainFrameError = viewModel::onMainFrameError,
        onShowJsDialog = viewModel::showJsDialog,
        onShowFileChooser = { callback ->
          pendingFileCallback?.onReceiveValue(null)
          pendingFileCallback = callback
          fileChooserLauncher.launch(arrayOf("*/*"))
          true
        },
        onShowCustomView = { view, callback ->
          customVideoView = view
          customVideoCallback = callback
        },
        onHideCustomView = {
          customVideoView = null
          customVideoCallback = null
        },
        onDownloadRequest = { url, userAgent, contentDisposition, mimeType ->
          enqueueDownload(
            context = context,
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            onStarted = { showSnackbar(downloadStartedMsg) },
            onFailed = { showSnackbar(downloadFailedMsg) },
          )
        },
        onExternalUri = { uri ->
          openExternalUri(
            context = context,
            uri = uri,
            onError = { showSnackbar(externalAppErrorMsg) },
          )
        },
        modifier = Modifier.fillMaxSize(),
      )

      // Top progress indicator when in fullscreen mode
      if (uiState.isFullscreen && uiState.isLoading && uiState.loadingProgress in 1..99) {
        LinearProgressIndicator(
          progress = { uiState.loadingProgress / 100f },
          modifier =
            Modifier
              .fillMaxWidth()
              .height(2.5.dp)
              .align(Alignment.TopCenter),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
      }

      // Restore controls pill in fullscreen mode
      AnimatedVisibility(
        visible = uiState.isFullscreen && customVideoView == null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
      ) {
        FilledTonalIconButton(
          onClick = { viewModel.toggleFullscreen(false) },
          modifier = Modifier.testTag("exit_fullscreen_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FullscreenExit,
            contentDescription = stringResource(R.string.action_show_controls),
            modifier = Modifier.size(22.dp),
          )
        }
      }

      // Error overlay
      val error = uiState.errorState
      if (error != null) {
        SigmaErrorOverlay(
          onRetry = {
            viewModel.clearError()
            webViewRef?.reload()
          },
          onGoHome = {
            viewModel.clearError()
            webViewRef?.loadUrl(SIGMA_HOME_URL)
          },
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Branded initial loading overlay
      AnimatedVisibility(
        visible = !uiState.hasInitialLoadFinished && uiState.errorState == null,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        SigmaLoadingOverlay(
          progress = uiState.loadingProgress,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // HTML5 fullscreen video container
      customVideoView?.let { videoView ->
        AndroidView(
          factory = { ctx ->
            FrameLayout(ctx).apply {
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              addView(videoView)
            }
          },
          modifier =
            Modifier
              .fillMaxSize()
              .background(MaterialTheme.colorScheme.scrim),
        )
      }
    }
  }

  // JavaScript alert / confirm / prompt dialogs
  uiState.jsDialogState?.let { dialog ->
    JsBridgeDialog(
      dialog = dialog,
      onDismiss = { confirmed, input -> viewModel.dismissJsDialog(confirmed, input) },
    )
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SigmaWebViewHost(
  initialUrl: String,
  onWebViewCreated: (WebView) -> Unit,
  onPageStarted: (String?, Boolean, Boolean) -> Unit,
  onPageFinished: (String?, String?, Boolean, Boolean) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onReceivedTitle: (String?) -> Unit,
  onNavigationHistoryUpdated: (Boolean, Boolean) -> Unit,
  onMainFrameError: (Int, String, String) -> Unit,
  onShowJsDialog: (JsDialogState) -> Unit,
  onShowFileChooser: (ValueCallback<Array<Uri>>) -> Boolean,
  onShowCustomView: (View, WebChromeClient.CustomViewCallback) -> Unit,
  onHideCustomView: () -> Unit,
  onDownloadRequest: (String, String, String, String) -> Unit,
  onExternalUri: (Uri) -> Unit,
  modifier: Modifier = Modifier,
) {
  AndroidView(
    modifier = modifier.testTag("sigma_webview"),
    factory = { context ->
      WebView(context).apply {
        val webView = this
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )

        CookieManager.getInstance().apply {
          setAcceptCookie(true)
          setAcceptThirdPartyCookies(webView, true)
        }

        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          databaseEnabled = true
          loadWithOverviewMode = true
          useWideViewPort = true
          setSupportZoom(true)
          builtInZoomControls = true
          displayZoomControls = false
          mediaPlaybackRequiresUserGesture = false
          allowFileAccess = false
          allowContentAccess = true
          cacheMode = WebSettings.LOAD_DEFAULT
          mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
          javaScriptCanOpenWindowsAutomatically = true
          setSupportMultipleWindows(false)
        }

        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val uri = request?.url ?: return false
              val scheme = uri.scheme?.lowercase().orEmpty()
              return if (scheme == "http" || scheme == "https") {
                false
              } else {
                onExternalUri(uri)
                true
              }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
              super.onPageStarted(view, url, favicon)
              onPageStarted(url, view?.canGoBack() == true, view?.canGoForward() == true)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
              super.onPageFinished(view, url)
              onPageFinished(
                url,
                view?.title,
                view?.canGoBack() == true,
                view?.canGoForward() == true,
              )
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
              super.doUpdateVisitedHistory(view, url, isReload)
              onNavigationHistoryUpdated(
                view?.canGoBack() == true,
                view?.canGoForward() == true,
              )
            }

            override fun onReceivedError(
              view: WebView?,
              request: WebResourceRequest?,
              error: WebResourceError?,
            ) {
              super.onReceivedError(view, request, error)
              if (request?.isForMainFrame == true) {
                onMainFrameError(
                  error?.errorCode ?: -1,
                  error?.description?.toString().orEmpty(),
                  request.url?.toString().orEmpty(),
                )
              }
            }
          }

        webChromeClient =
          object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
              super.onProgressChanged(view, newProgress)
              onProgressChanged(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
              super.onReceivedTitle(view, title)
              onReceivedTitle(title)
            }

            override fun onShowFileChooser(
              webView: WebView?,
              filePathCallback: ValueCallback<Array<Uri>>?,
              fileChooserParams: FileChooserParams?,
            ): Boolean {
              val callback = filePathCallback ?: return false
              return onShowFileChooser(callback)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
              if (view != null && callback != null) {
                onShowCustomView(view, callback)
              } else {
                super.onShowCustomView(view, callback)
              }
            }

            override fun onHideCustomView() {
              onHideCustomView()
              super.onHideCustomView()
            }

            override fun onJsAlert(
              view: WebView?,
              url: String?,
              message: String?,
              result: JsResult?,
            ): Boolean {
              val res = result ?: return false
              onShowJsDialog(JsDialogState.Alert(message.orEmpty(), res))
              return true
            }

            override fun onJsConfirm(
              view: WebView?,
              url: String?,
              message: String?,
              result: JsResult?,
            ): Boolean {
              val res = result ?: return false
              onShowJsDialog(JsDialogState.Confirm(message.orEmpty(), res))
              return true
            }

            override fun onJsPrompt(
              view: WebView?,
              url: String?,
              message: String?,
              defaultValue: String?,
              result: JsPromptResult?,
            ): Boolean {
              val res = result ?: return false
              onShowJsDialog(
                JsDialogState.Prompt(
                  message = message.orEmpty(),
                  defaultValue = defaultValue.orEmpty(),
                  result = res,
                ),
              )
              return true
            }
          }

        setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
          onDownloadRequest(url, userAgent, contentDisposition, mimeType)
        }

        onWebViewCreated(this)
        loadUrl(initialUrl)
      }
    },
  )
}

@Composable
private fun SigmaLoadingOverlay(
  progress: Int,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier.background(
        Brush.verticalGradient(
          colors =
            listOf(
              MaterialTheme.colorScheme.background,
              MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            ),
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 360.dp)
          .padding(horizontal = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
      ) {
        Image(
          painter = painterResource(R.drawable.sigma_app_icon_1797601050521),
          contentDescription = stringResource(R.string.sigma_emblem_cd),
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(88.dp),
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = stringResource(R.string.loading_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )

      Text(
        text = stringResource(R.string.loading_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      LinearProgressIndicator(
        progress = { (progress.coerceAtLeast(8)) / 100f },
        modifier =
          Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
      )
    }
  }
}

@Composable
private fun SigmaErrorOverlay(
  onRetry: () -> Unit,
  onGoHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .background(MaterialTheme.colorScheme.background)
        .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    ElevatedCard(
      modifier = Modifier.widthIn(max = 460.dp),
      shape = RoundedCornerShape(24.dp),
      colors =
        CardDefaults.elevatedCardColors(
          containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
      Column(
        modifier = Modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.errorContainer,
        ) {
          Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp).size(32.dp),
          )
        }

        Text(
          text = stringResource(R.string.error_title),
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )

        Text(
          text = stringResource(R.string.error_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = onGoHome,
            modifier = Modifier.weight(1f).testTag("error_home_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Home,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.action_home),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Button(
            onClick = onRetry,
            modifier = Modifier.weight(1f).testTag("error_retry_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.action_retry),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun JsBridgeDialog(
  dialog: JsDialogState,
  onDismiss: (confirmed: Boolean, promptInput: String?) -> Unit,
) {
  var promptText by remember(dialog) {
    mutableStateOf((dialog as? JsDialogState.Prompt)?.defaultValue.orEmpty())
  }

  AlertDialog(
    onDismissRequest = { onDismiss(false, null) },
    title = {
      Text(
        text =
          when (dialog) {
            is JsDialogState.Alert -> stringResource(R.string.dialog_alert_title)
            is JsDialogState.Confirm, is JsDialogState.Prompt ->
              stringResource(R.string.dialog_confirm_title)
          },
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = dialog.message)
        if (dialog is JsDialogState.Prompt) {
          OutlinedTextField(
            value = promptText,
            onValueChange = { promptText = it },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("js_prompt_input"),
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onDismiss(true, promptText) },
        modifier = Modifier.testTag("js_dialog_confirm_button"),
      ) {
        Text(stringResource(R.string.dialog_ok))
      }
    },
    dismissButton = {
      if (dialog !is JsDialogState.Alert) {
        TextButton(
          onClick = { onDismiss(false, null) },
          modifier = Modifier.testTag("js_dialog_cancel_button"),
        ) {
          Text(stringResource(R.string.dialog_cancel))
        }
      }
    },
  )
}

private fun shareUrl(context: Context, url: String, title: String) {
  val sendIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, title)
      putExtra(Intent.EXTRA_TEXT, url)
    }
  runCatching {
    context.startActivity(Intent.createChooser(sendIntent, title))
  }
}

private fun openExternalUri(context: Context, uri: Uri, onError: () -> Unit) {
  val intent = Intent(Intent.ACTION_VIEW, uri).apply {
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  }
  runCatching {
    context.startActivity(intent)
  }.onFailure {
    onError()
  }
}

private fun enqueueDownload(
  context: Context,
  url: String,
  userAgent: String,
  contentDisposition: String,
  mimeType: String,
  onStarted: () -> Unit,
  onFailed: () -> Unit,
) {
  runCatching {
    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
    val request =
      DownloadManager.Request(url.toUri()).apply {
        setMimeType(mimeType)
        addRequestHeader("User-Agent", userAgent)
        setDescription(url)
        setTitle(fileName)
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
      }
    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    dm.enqueue(request)
    onStarted()
  }.onFailure {
    onFailed()
  }
}
