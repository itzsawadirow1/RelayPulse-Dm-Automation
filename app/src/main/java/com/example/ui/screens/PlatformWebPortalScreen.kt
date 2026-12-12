package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.ChatTarget
import com.example.model.ChatType
import com.example.model.PlatformType
import com.example.model.WebInboxThread
import com.example.network.CrossPlatformMessagingClient
import com.example.ui.components.PlatformBadge
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private const val DESKTOP_CHROME_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlatformWebPortalScreen(
    platformType: PlatformType,
    dispatchTarget: ChatTarget?,
    pendingMessage: String?,
    onBack: () -> Unit,
    onSessionDetected: (PlatformType) -> Unit,
    onThreadsImported: (PlatformType, List<WebInboxThread>) -> Unit,
    onDispatchCompleted: (ChatTarget, String, Boolean, String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageProgress by remember(platformType) { mutableIntStateOf(0) }
    var hasLoadedFirstFrame by remember(platformType) { mutableStateOf(false) }
    var loadErrorMessage by remember(platformType) { mutableStateOf<String?>(null) }

    // Use Mobile Chrome UA for login screens (prevents TikTok/IG desktop dark/black screen),
    // and switch to Desktop Chrome UA when opening DMs/messages or Snapchat Web.
    var useDesktopMode by remember(platformType, dispatchTarget?.id) {
        mutableStateOf(
            dispatchTarget != null ||
                (platformType == PlatformType.SNAPCHAT && CrossPlatformMessagingClient.hasActiveWebCookies(platformType))
        )
    }

    var currentUrl by remember(platformType, dispatchTarget?.id) {
        mutableStateOf(
            if (dispatchTarget != null) {
                platformType.messagesUrl
            } else if (CrossPlatformMessagingClient.hasActiveWebCookies(platformType)) {
                platformType.messagesUrl
            } else {
                platformType.loginUrl
            }
        )
    }
    var isLoggedIn by remember(platformType) {
        mutableStateOf(CrossPlatformMessagingClient.hasActiveWebCookies(platformType))
    }
    var sessionSavedNotified by remember(platformType) { mutableStateOf(false) }
    var portalHint by remember(platformType, dispatchTarget?.id) {
        mutableStateOf(
            if (dispatchTarget != null && !pendingMessage.isNullOrBlank()) {
                "جاري فتح محادثة ${dispatchTarget.title} لإرسال: $pendingMessage"
            } else {
                "سجّل الدخول إلى حساب ${platformType.displayName} ثم اضغط (فتح الرسائل) أو (جلب المحادثات)"
            }
        )
    }
    var autoDispatchAttempted by remember(dispatchTarget?.id, pendingMessage) {
        mutableStateOf(false)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn && !sessionSavedNotified) {
            sessionSavedNotified = true
            onSessionDetected(platformType)
        }
    }

    // Trigger automated DOM send once logged in and on the messages page
    LaunchedEffect(dispatchTarget?.id, pendingMessage, currentUrl, pageProgress, isLoggedIn) {
        val target = dispatchTarget ?: return@LaunchedEffect
        val msg = pendingMessage?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (autoDispatchAttempted) return@LaunchedEffect
        if (pageProgress < 100) return@LaunchedEffect

        val onMessagesRoute = when (platformType) {
            PlatformType.TIKTOK -> currentUrl.contains("/messages")
            PlatformType.INSTAGRAM -> currentUrl.contains("/direct")
            PlatformType.SNAPCHAT -> currentUrl.contains("web.snapchat.com")
            PlatformType.WEBHOOK -> false
        }
        if (!onMessagesRoute) return@LaunchedEffect

        autoDispatchAttempted = true
        portalHint = "تم فتح صندوق الرسائل — جاري البحث عن ${target.title} وإرسال الرسالة..."
        delay(1800L)

        val wv = webViewRef ?: return@LaunchedEffect
        val escapedTitle = JSONObject.quote(target.title)
        val escapedMsg = JSONObject.quote(msg)
        val js = buildAutoSendJavascript(escapedTitle, escapedMsg)

        wv.evaluateJavascript(js) { rawResult ->
            val clean = rawResult?.trim('"').orEmpty()
            when {
                clean.startsWith("SENT_OK") -> {
                    portalHint = "تم إرسال الرسالة تلقائياً إلى ${target.title} ✓"
                    onDispatchCompleted(
                        target,
                        msg,
                        true,
                        "تم الإرسال عبر جلسة ${platformType.displayName} المباشرة"
                    )
                }
                clean.startsWith("CHAT_OPENED") -> {
                    portalHint = "تم فتح محادثة ${target.title} وكتابة الرسالة — اضغط إرسال إن لزم"
                }
                else -> {
                    portalHint = "اختر محادثة ${target.title} من القائمة ثم اضغط (إرسال الرسالة)"
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlatformBadge(platform = platformType)
                        Text(
                            text = if (dispatchTarget != null) "إرسال إلى ${dispatchTarget.title}" else "بوابة ${platformType.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("web_portal_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            CrossPlatformMessagingClient.clearWebSession(platformType)
                            loadErrorMessage = null
                            isLoggedIn = false
                            sessionSavedNotified = false
                            portalHint = "تم تسجيل الخروج من جلسة ${platformType.displayName}. سجّل الحساب الذي تريد استخدامه."
                            useDesktopMode = false
                            currentUrl = platformType.loginUrl
                            webViewRef?.apply {
                                settings.userAgentString = MOBILE_CHROME_UA
                                CookieManager.getInstance().removeAllCookies(null)
                                CookieManager.getInstance().flush()
                                loadUrl(platformType.loginUrl)
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = "تسجيل خروج وتبديل الحساب",
                        )
                    }
                    IconButton(
                        onClick = {
                            val nextDesktop = !useDesktopMode
                            useDesktopMode = nextDesktop
                            webViewRef?.apply {
                                settings.userAgentString = if (nextDesktop) DESKTOP_CHROME_UA else MOBILE_CHROME_UA
                                loadErrorMessage = null
                                reload()
                            }
                            portalHint = if (nextDesktop) {
                                "تم التبديل إلى عرض سطح المكتب"
                            } else {
                                "تم التبديل إلى عرض الجوال"
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (useDesktopMode) Icons.Rounded.PhoneAndroid else Icons.Rounded.Computer,
                            contentDescription = "تبديل وضع العرض",
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "فتح في المتصفح")
                    }
                    IconButton(
                        onClick = {
                            loadErrorMessage = null
                            webViewRef?.reload()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "تحديث الصفحة")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (isLoggedIn) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = portalHint,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (dispatchTarget != null && !pendingMessage.isNullOrBlank()) {
                            Button(
                                onClick = {
                                    val wv = webViewRef ?: return@Button
                                    val js = buildAutoSendJavascript(
                                        JSONObject.quote(dispatchTarget.title),
                                        JSONObject.quote(pendingMessage),
                                    )
                                    wv.evaluateJavascript(js) { raw ->
                                        val clean = raw?.trim('"').orEmpty()
                                        if (clean.startsWith("SENT_OK")) {
                                            portalHint = "تم الإرسال إلى ${dispatchTarget.title} ✓"
                                            onDispatchCompleted(
                                                dispatchTarget,
                                                pendingMessage,
                                                true,
                                                "تم الإرسال عبر بوابة ${platformType.displayName}"
                                            )
                                        } else {
                                            portalHint = "تأكد من فتح المحادثة ثم أعد الضغط على إرسال"
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("web_portal_send_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إرسال الرسالة الآن")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    loadErrorMessage = null
                                    useDesktopMode = true
                                    webViewRef?.apply {
                                        settings.userAgentString = DESKTOP_CHROME_UA
                                        loadUrl(platformType.messagesUrl)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("فتح الرسائل")
                            }
                            Button(
                                onClick = {
                                    val wv = webViewRef ?: return@Button
                                    wv.evaluateJavascript(buildSyncThreadsJavascript(platformType)) { raw ->
                                        val parsed = parseThreadsJson(raw)
                                        if (parsed.isNotEmpty()) {
                                            onThreadsImported(platformType, parsed)
                                            portalHint = "تم جلب ${parsed.size} محادثة إلى صندوقك ✓"
                                        } else {
                                            portalHint = "سجّل الدخول ثم افتح قائمة الرسائل وبعدها اضغط جلب المحادثات"
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("web_sync_dms_button"),
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("جلب المحادثات")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (isLoggedIn) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ),
                ) {
                    Text(
                        text = "جلسة ${platformType.displayName} نشطة ومربوطة بحسابك",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)

                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            layoutDirection = View.LAYOUT_DIRECTION_LTR
                            setBackgroundColor(AndroidColor.WHITE)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                @Suppress("DEPRECATION")
                                databaseEnabled = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(false)
                                userAgentString = if (useDesktopMode) DESKTOP_CHROME_UA else MOBILE_CHROME_UA
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            }
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                    if (newProgress >= 35) {
                                        hasLoadedFirstFrame = true
                                    }
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    if (url.startsWith("http://") || url.startsWith("https://")) {
                                        // Automatically switch to desktop mode when entering /messages or web.snapchat.com
                                        val needsDesktop = url.contains("tiktok.com/messages") ||
                                            url.contains("instagram.com/direct") ||
                                            url.contains("web.snapchat.com")
                                        if (needsDesktop && !useDesktopMode) {
                                            useDesktopMode = true
                                            view?.settings?.userAgentString = DESKTOP_CHROME_UA
                                        }
                                        return false
                                    }
                                    // Block custom deep-link schemes (intent://, snssdk://, tiktok://, instagram://)
                                    // so WebView stays on the web login page instead of showing a blank/black error screen.
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loadErrorMessage = null
                                    if (!url.isNullOrBlank()) currentUrl = url
                                }

                                override fun onPageCommitVisible(view: WebView?, url: String?) {
                                    hasLoadedFirstFrame = true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    hasLoadedFirstFrame = true
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    CookieManager.getInstance().flush()
                                    isLoggedIn = CrossPlatformMessagingClient.hasActiveWebCookies(platformType)
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        hasLoadedFirstFrame = true
                                        loadErrorMessage = error?.description?.toString()
                                            ?: "تعذر تحميل صفحة ${platformType.displayName}"
                                    }
                                }
                            }
                            loadUrl(currentUrl)
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        val desiredUa = if (useDesktopMode) DESKTOP_CHROME_UA else MOBILE_CHROME_UA
                        if (wv.settings.userAgentString != desiredUa) {
                            wv.settings.userAgentString = desiredUa
                        }
                    },
                )

                if (!hasLoadedFirstFrame && loadErrorMessage == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "جاري فتح صفحة تسجيل دخول ${platformType.displayName}...",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "إذا تأخر التحميل يمكنك استخدام زر التبديل أو الفتح في المتصفح بالأعلى.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                val err = loadErrorMessage
                if (!err.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text(
                                text = "تعذر تحميل صفحة ${platformType.displayName}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        loadErrorMessage = null
                                        hasLoadedFirstFrame = false
                                        webViewRef?.loadUrl(platformType.loginUrl)
                                    }
                                ) {
                                    Text("إعادة المحاولة")
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(platformType.loginUrl)))
                                        }
                                    }
                                ) {
                                    Text("فتح في المتصفح")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildSyncThreadsJavascript(platformType: PlatformType): String = """
(function() {
  try {
    var items = [];
    var seen = {};
    var selectors = [
      '[data-e2e="chat-list-item"]',
      '[class*="DivConversationItem"]',
      '[role="listitem"]',
      '[role="row"]',
      'a[href*="/direct/t/"]'
    ];
    var nodes = document.querySelectorAll(selectors.join(','));
    for (var i = 0; i < nodes.length && items.length < 30; i++) {
      var el = nodes[i];
      var text = (el.innerText || '').trim();
      if (!text || text.length < 2) continue;
      var lines = text.split('\n').map(function(l) { return l.trim(); }).filter(function(l) { return l.length > 0; });
      if (lines.length === 0) continue;
      var title = lines[0].slice(0, 80);
      if (seen[title]) continue;
      seen[title] = true;
      var preview = lines.length > 1 ? lines.slice(1).join(' • ').slice(0, 200) : '';
      var href = el.getAttribute('href') || '';
      var isGroup = title.indexOf('،') >= 0 || title.indexOf(',') >= 0 || preview.indexOf('أعضاء') >= 0 || preview.toLowerCase().indexOf('group') >= 0;
      items.push({
        externalChatId: href ? href : ('${platformType.shortTag}_' + title.toLowerCase().replace(/[^a-z0-9\u0600-\u06FF]/g, '_')).slice(0, 90),
        title: title,
        chatType: isGroup ? 'GROUP' : 'PERSON',
        subtitle: '${platformType.displayName} Web',
        lastMessage: preview
      });
    }
    return JSON.stringify(items);
  } catch (e) {
    return '[]';
  }
})();
""".trimIndent()

private fun buildAutoSendJavascript(targetTitleJson: String, messageJson: String): String = """
(function() {
  try {
    var targetTitle = ($targetTitleJson || '').toLowerCase().trim();
    var msgText = $messageJson || '';
    var listItems = document.querySelectorAll('[data-e2e="chat-list-item"], [class*="DivConversationItem"], [role="listitem"], [role="row"], a[href*="/direct/t/"]');
    var clickedChat = false;
    for (var i = 0; i < listItems.length; i++) {
      var txt = (listItems[i].innerText || '').toLowerCase();
      if (targetTitle && txt.indexOf(targetTitle) !== -1) {
        listItems[i].click();
        clickedChat = true;
        break;
      }
    }
    var composer = document.querySelector('[data-e2e="message-input-area"] [contenteditable="true"], div[contenteditable="true"][role="textbox"], div[contenteditable="true"], textarea[placeholder]');
    if (!composer) {
      return clickedChat ? 'CHAT_OPENED' : 'COMPOSER_NOT_FOUND';
    }
    composer.focus();
    if (composer.tagName === 'TEXTAREA' || composer.tagName === 'INPUT') {
      var nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype, 'value') || Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
      if (nativeSetter && nativeSetter.set) {
        nativeSetter.set.call(composer, msgText);
      } else {
        composer.value = msgText;
      }
      composer.dispatchEvent(new Event('input', { bubbles: true }));
    } else {
      document.execCommand('selectAll', false, null);
      document.execCommand('insertText', false, msgText);
      composer.dispatchEvent(new InputEvent('input', { bubbles: true, data: msgText, inputType: 'insertText' }));
    }
    var sendBtn = document.querySelector('[data-e2e="message-send"], button[type="submit"], [aria-label*="Send"], [aria-label*="إرسال"]');
    if (sendBtn && !sendBtn.disabled) {
      sendBtn.click();
      return 'SENT_OK';
    }
    var enterEvt = new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true });
    composer.dispatchEvent(enterEvt);
    return 'SENT_OK';
  } catch (e) {
    return 'ERROR:' + e.message;
  }
})();
""".trimIndent()

private fun parseThreadsJson(raw: String?): List<WebInboxThread> {
    if (raw.isNullOrBlank() || raw == "null") return emptyList()
    return runCatching {
        val unwrapped = if (raw.startsWith("\"")) {
            JSONObject("{\"v\":$raw}").getString("v")
        } else {
            raw
        }
        val arr = JSONArray(unwrapped)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val extId = obj.optString("externalChatId").trim()
                if (title.isBlank() || extId.isBlank()) continue
                add(
                    WebInboxThread(
                        externalChatId = extId,
                        title = title,
                        chatType = ChatType.safeValueOf(obj.optString("chatType")),
                        subtitle = obj.optString("subtitle"),
                        lastMessage = obj.optString("lastMessage"),
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}
