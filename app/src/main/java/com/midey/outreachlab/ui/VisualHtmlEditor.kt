package com.midey.outreachlab.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Base64
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.midey.outreachlab.data.SavedBlock
import com.midey.outreachlab.ui.components.CollapsibleSubSection
import com.midey.outreachlab.ui.components.CompactButton
import com.midey.outreachlab.ui.components.CompactOutlinedButton
import com.midey.outreachlab.ui.components.FilterPillButton
import com.midey.outreachlab.ui.components.GlowProgressBar
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.parseHexColorOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.resume

internal fun safelyDestroyWebView(wv: WebView, jsBridgeName: String? = null) {
    runCatching {
        wv.stopLoading()
        if (jsBridgeName != null) {
            wv.removeJavascriptInterface(jsBridgeName)
        }
        wv.clearHistory()
        wv.removeAllViews()
        wv.destroy()
    }
}

internal fun installSafeWebViewClient(
    wv: WebView,
    onPageLoading: (Boolean) -> Unit = {},
    onRenderCrash: () -> Unit
) {
    wv.webViewClient = object : WebViewClient() {
        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
            onPageLoading(true)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            onPageLoading(false)
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            onPageLoading(false)
            if (view != null) {
                safelyDestroyWebView(view, "AndroidBridge")
            }
            onRenderCrash()
            return true
        }
    }
}

class HtmlClipboardFlattener(context: Context) {
    private val appContext = context.applicationContext
    private var webView: WebView? = null

    private fun obtainWebView(): WebView? {
        webView?.let { return it }
        return runCatching {
            WebView(appContext).apply {
                @SuppressLint("SetJavaScriptEnabled")
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
            }.also { webView = it }
        }.getOrNull()
    }

    suspend fun flatten(rawHtml: String): String {
        if (rawHtml.isBlank()) return rawHtml
        return withContext(Dispatchers.Main) {
            val wv = obtainWebView() ?: return@withContext rawHtml
            withTimeoutOrNull(1800L) {
                suspendCancellableCoroutine { cont ->
                    val docHtml = """
                        <!doctype html><html><head><meta charset="utf-8"><style>
                        body{margin:0;padding:0;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,Arial,sans-serif;font-size:15px;line-height:1.55;color:#111827;background:#ffffff;}
                        img{max-width:100%;height:auto;}
                        table{border-collapse:collapse;}
                        </style></head><body>$rawHtml</body></html>
                    """.trimIndent()

                    wv.webViewClient = object : WebViewClient() {
                        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                            view?.let { safelyDestroyWebView(it) }
                            webView = null
                            if (cont.isActive) cont.resume(rawHtml)
                            return true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            val js = """
                                (function(){
                                  try {
                                    var PROPS = ['color','background-color','font-family','font-size','font-weight','font-style','text-decoration-line','text-align','line-height','letter-spacing','margin-top','margin-right','margin-bottom','margin-left','padding-top','padding-right','padding-bottom','padding-left','border-top-width','border-top-style','border-top-color','border-right-width','border-right-style','border-right-color','border-bottom-width','border-bottom-style','border-bottom-color','border-left-width','border-left-style','border-left-color','border-radius','display','vertical-align','list-style-type','white-space'];
                                    var SIZED = {TABLE:1,TD:1,TH:1,IMG:1,DIV:1,TR:1};
                                    var nodes = [document.body].concat(Array.prototype.slice.call(document.body.querySelectorAll('*')));
                                    for(var i=0;i<nodes.length;i++){
                                      var el = nodes[i];
                                      if(/^(SCRIPT|STYLE|LINK|META|TITLE)$/.test(el.tagName)) continue;
                                      var cs = window.getComputedStyle(el);
                                      var decls = [];
                                      for(var j=0;j<PROPS.length;j++){
                                        var p = PROPS[j];
                                        var v = cs.getPropertyValue(p).trim();
                                        if(!v) continue;
                                        if(/^border-.*-color$/.test(p)){
                                          var side = p.split('-')[1];
                                          if(cs.getPropertyValue('border-'+side+'-width').trim() === '0px') continue;
                                        }
                                        if(p === 'background-color' && (v === 'rgba(0, 0, 0, 0)' || v === 'transparent')) continue;
                                        decls.push(p+':'+v);
                                      }
                                      if(SIZED[el.tagName]){
                                        var st = el.getAttribute('style') || '';
                                        if(/TABLE|TD|TH|IMG/.test(el.tagName) || /(?:^|;)\s*width\s*:/i.test(st)){
                                          var w = cs.getPropertyValue('width').trim();
                                          if(w && w !== 'auto') decls.push('width:'+w);
                                        }
                                        if(el.tagName === 'IMG' || /(?:^|;)\s*height\s*:/i.test(st)){
                                          var h = cs.getPropertyValue('height').trim();
                                          if(h && h !== 'auto') decls.push('height:'+h);
                                        }
                                      }
                                      var own = (el.getAttribute('style') || '').trim().replace(/;$/,'');
                                      if(decls.length){
                                        el.setAttribute('style', own ? decls.join(';')+';'+own : decls.join(';'));
                                      }
                                    }
                                    document.querySelectorAll('style,link,script').forEach(function(n){n.remove();});
                                    document.body.querySelectorAll('[class]').forEach(function(n){n.removeAttribute('class');});
                                    var first = document.body.firstElementChild;
                                    if(first){ first.style.marginTop='0px'; }
                                    return document.body.innerHTML;
                                  } catch(e) { return null; }
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(js) { rawResult ->
                                val decoded = runCatching {
                                    if (rawResult == null || rawResult == "null") rawHtml
                                    else JSONObject("{\"v\":$rawResult}").getString("v")
                                }.getOrDefault(rawHtml)
                                if (cont.isActive) cont.resume(decoded)
                            }
                        }
                    }
                    wv.loadDataWithBaseURL(null, docHtml, "text/html", "UTF-8", null)
                }
            } ?: rawHtml
        }
    }
}

fun wrapSelectionInCode(
    tfv: TextFieldValue,
    prefix: String,
    suffix: String,
    placeholder: String = "text"
): TextFieldValue {
    val start = tfv.selection.min.coerceIn(0, tfv.text.length)
    val end = tfv.selection.max.coerceIn(0, tfv.text.length)
    val selected = tfv.text.substring(start, end).ifEmpty { placeholder }
    val inserted = "$prefix$selected$suffix"
    val updated = tfv.text.substring(0, start) + inserted + tfv.text.substring(end)
    return TextFieldValue(updated, TextRange(start + prefix.length, start + prefix.length + selected.length))
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HtmlCodeRichToolsBar(
    codeValue: TextFieldValue,
    onCodeChange: (TextFieldValue) -> Unit
) {
    val p = LocalGlowPalette.current
    var expanded by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrl by remember { mutableStateOf("https://") }
    var textColorHex by remember { mutableStateOf("#0EA5E9") }
    var highlightHex by remember { mutableStateOf("#FEF08A") }

    CollapsibleSubSection(
        title = "Rich text tools",
        expanded = expanded,
        onToggle = { expanded = !expanded },
        accent = p.sky
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToolChip("B") { onCodeChange(wrapSelectionInCode(codeValue, "<strong>", "</strong>", "bold")) }
                ToolChip("I") { onCodeChange(wrapSelectionInCode(codeValue, "<em>", "</em>", "italic")) }
                ToolChip("U") { onCodeChange(wrapSelectionInCode(codeValue, "<u>", "</u>", "underlined")) }
                ToolChip("S") { onCodeChange(wrapSelectionInCode(codeValue, "<del>", "</del>", "strike")) }
                ToolChip("12px") { onCodeChange(wrapSelectionInCode(codeValue, "<span style=\"font-size:12px;\">", "</span>")) }
                ToolChip("14px") { onCodeChange(wrapSelectionInCode(codeValue, "<span style=\"font-size:14px;\">", "</span>")) }
                ToolChip("18px") { onCodeChange(wrapSelectionInCode(codeValue, "<span style=\"font-size:18px;\">", "</span>")) }
                ToolChip("24px") { onCodeChange(wrapSelectionInCode(codeValue, "<span style=\"font-size:24px;\">", "</span>")) }
                ToolChip("• List") { onCodeChange(wrapSelectionInCode(codeValue, "<ul style=\"padding-left:20px;\">\n  <li>", "</li>\n</ul>", "Item")) }
                ToolChip("1. List") { onCodeChange(wrapSelectionInCode(codeValue, "<ol style=\"padding-left:20px;\">\n  <li>", "</li>\n</ol>", "Step 1")) }
                ToolChip("Left") { onCodeChange(wrapSelectionInCode(codeValue, "<div style=\"text-align:left;\">", "</div>")) }
                ToolChip("Center") { onCodeChange(wrapSelectionInCode(codeValue, "<div style=\"text-align:center;\">", "</div>")) }
                ToolChip("Right") { onCodeChange(wrapSelectionInCode(codeValue, "<div style=\"text-align:right;\">", "</div>")) }
                ToolChip("Justify") { onCodeChange(wrapSelectionInCode(codeValue, "<div style=\"text-align:justify;\">", "</div>")) }
                ToolChip("Link") { showLinkDialog = true }
                ToolChip("<hr />") { onCodeChange(wrapSelectionInCode(codeValue, "<hr style=\"border:0;border-top:1px solid #cbd5e1;margin:16px 0;\" />", "", "")) }
                ToolChip("<br />") { onCodeChange(wrapSelectionInCode(codeValue, "<br />", "", "")) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = textColorHex, onValueChange = { textColorHex = it }, label = { Text("Text Hex", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                CompactOutlinedButton("Apply Color", onClick = { onCodeChange(wrapSelectionInCode(codeValue, "<span style=\"color:$textColorHex;\">", "</span>")) })
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = highlightHex, onValueChange = { highlightHex = it }, label = { Text("Bg Hex", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                CompactOutlinedButton("Highlight", onClick = { onCodeChange(wrapSelectionInCode(codeValue, "<span style=\"background-color:$highlightHex;\">", "</span>")) })
            }
        }
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = p.surface1,
            title = { Text("Insert Link", color = p.textPrimary) },
            text = { OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                CompactButton("Insert", onClick = {
                    onCodeChange(wrapSelectionInCode(codeValue, "<a href=\"$linkUrl\" style=\"color:#0EA5E9;\">", "</a>", "Click here"))
                    showLinkDialog = false
                })
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToolChip(label: String, onClick: () -> Unit) {
    val p = LocalGlowPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(p.surface1)
            .border(1.dp, p.borderStrong, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = p.textPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

private class VisualWebViewState(var lastZoom: Int = 100)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun VisualHtmlEditorPanel(
    htmlValue: String,
    savedColors: List<String>,
    savedBlocks: List<SavedBlock>,
    showFormattingTools: Boolean = true,
    onHtmlChanged: (String) -> Unit,
    onSaveColor: (String) -> Unit,
    onSaveBlock: (String, String) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onToast: (String) -> Unit = {}
) {
    val p = LocalGlowPalette.current
    val context = LocalContext.current
    var toolsExpanded by remember { mutableStateOf(true) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var mobileWidth by remember { mutableIntStateOf(0) }
    var diagnosticOutput by remember { mutableStateOf<String?>(null) }
    var hasUnsyncedEdits by remember { mutableStateOf(false) }

    var showImageDialog by remember { mutableStateOf(false) }
    var showCtaDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }

    var customColorHex by remember { mutableStateOf("#0EA5E9") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastSyncedFromWeb by remember { mutableStateOf(htmlValue) }
    var visualRenderKey by remember { mutableIntStateOf(0) }
    var showExpandedEditor by remember { mutableStateOf(false) }
    var expandedSeedHtml by remember { mutableStateOf(htmlValue) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            runCatching {
                val bytes = context.contentResolver.openInputStream(it)?.use { s -> s.readBytes() }
                if (bytes != null) {
                    if (bytes.size > 1_048_576) {
                        diagnosticOutput = "Image exceeds 1 MB limit (${bytes.size / 1024} KB). Host image via URL for better email deliverability."
                    } else {
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        val mime = context.contentResolver.getType(it) ?: "image/png"
                        val imgHtml = "<img src=\"data:$mime;base64,$b64\" style=\"max-width:100%;height:auto;\" alt=\"Embedded image\" />"
                        webViewRef?.evaluateJavascript("insertHtmlFragment(${JSONObject.quote(imgHtml)});", null)
                    }
                }
            }
        }
    }

    fun execCmd(cmd: String, arg: String = "") {
        webViewRef?.evaluateJavascript("document.execCommand(${JSONObject.quote(cmd)}, false, ${JSONObject.quote(arg)}); markDirty();", null)
    }

    fun insertHtml(fragment: String) {
        webViewRef?.evaluateJavascript("insertHtmlFragment(${JSONObject.quote(fragment)});", null)
    }

    fun applyBlockStyle(cssProp: String, cssVal: String) {
        webViewRef?.evaluateJavascript("styleSelectedBlock(${JSONObject.quote(cssProp)}, ${JSONObject.quote(cssVal)});", null)
    }

    fun syncVisualNow() {
        webViewRef?.evaluateJavascript("syncBodyNow();", null)
    }

    fun openExpandedVisualEditor() {
        val wv = webViewRef
        if (wv != null) {
            wv.evaluateJavascript("ed.innerHTML") { raw ->
                expandedSeedHtml = runCatching {
                    if (raw == null || raw == "null") htmlValue else JSONObject("{\"v\":$raw}").getString("v")
                }.getOrDefault(htmlValue)
                showExpandedEditor = true
            }
        } else {
            expandedSeedHtml = htmlValue
            showExpandedEditor = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterPillButton(
                label = if (hasUnsyncedEdits) "Sync ★" else "Synced ✓",
                selected = hasUnsyncedEdits,
                accent = if (hasUnsyncedEdits) p.amber else p.sky,
                onClick = { syncVisualNow() }
            )
            FilterPillButton(
                label = "Expand ⛶",
                selected = false,
                accent = p.sky,
                onClick = { openExpandedVisualEditor() }
            )
            ToolChip("-") { zoomPercent = (zoomPercent - 10).coerceAtLeast(50) }
            ToolChip("${zoomPercent}%") { zoomPercent = 100 }
            ToolChip("+") { zoomPercent = (zoomPercent + 10).coerceAtMost(200) }
            FilterPillButton("Desktop", mobileWidth == 0, { mobileWidth = 0 })
            FilterPillButton("320px", mobileWidth == 320, { mobileWidth = 320 })
            FilterPillButton("375px", mobileWidth == 375, { mobileWidth = 375 })
            FilterPillButton("414px", mobileWidth == 414, { mobileWidth = 414 })
        }

        // Fixed-height status strip so first keystroke never shifts WebView Y position
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (hasUnsyncedEdits) p.amber.copy(alpha = 0.14f) else p.surface2,
                    RoundedCornerShape(8.dp)
                )
                .border(
                    1.dp,
                    if (hasUnsyncedEdits) p.amber else p.borderSubtle,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (hasUnsyncedEdits) "Unsynced edits — tap Sync to save" else "Manual Sync active · zero keystroke save lag",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = if (hasUnsyncedEdits) p.amber else p.textMuted,
                modifier = Modifier.weight(1f)
            )
            if (hasUnsyncedEdits) {
                Text(
                    text = "Sync",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.amber,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { syncVisualNow() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (showFormattingTools) {
            CollapsibleSubSection(
                title = "Formatting tools",
                expanded = toolsExpanded,
                onToggle = { toolsExpanded = !toolsExpanded },
                accent = p.sky
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                var fontMenuOpen by remember { mutableStateOf(false) }
                val fonts = listOf(
                    "System UI" to "-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,sans-serif",
                    "Arial" to "Arial,sans-serif",
                    "Helvetica" to "Helvetica,sans-serif",
                    "Helvetica Neue" to "Helvetica Neue,sans-serif",
                    "Tahoma" to "Tahoma,sans-serif",
                    "Trebuchet" to "Trebuchet MS,sans-serif",
                    "Verdana" to "Verdana,sans-serif",
                    "Lucida Sans" to "Lucida Sans Unicode,sans-serif",
                    "Georgia" to "Georgia,serif",
                    "Times New Roman" to "Times New Roman,serif",
                    "Palatino" to "Palatino Linotype,serif",
                    "Courier New" to "Courier New,monospace",
                    "Lucida Console" to "Lucida Console,monospace"
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolChip("Undo") { execCmd("undo") }
                    ToolChip("Redo") { execCmd("redo") }
                    ToolChip("P") { execCmd("formatBlock", "p") }
                    ToolChip("H1") { execCmd("formatBlock", "h1") }
                    ToolChip("H2") { execCmd("formatBlock", "h2") }
                    ToolChip("H3") { execCmd("formatBlock", "h3") }
                    ToolChip("Quote") { execCmd("formatBlock", "blockquote") }
                    ToolChip("Clear") { execCmd("removeFormat") }
                    Box {
                        ToolChip("Font ▾") { fontMenuOpen = true }
                        DropdownMenu(expanded = fontMenuOpen, onDismissRequest = { fontMenuOpen = false }) {
                            fonts.forEach { (label, stack) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = { execCmd("fontName", stack); fontMenuOpen = false }
                                )
                            }
                        }
                    }
                    listOf("12px" to "2", "14px" to "3", "16px" to "3", "18px" to "4", "24px" to "5", "32px" to "6").forEach { (lbl, sz) ->
                        ToolChip(lbl) { execCmd("fontSize", sz) }
                    }
                    ToolChip("B") { execCmd("bold") }
                    ToolChip("I") { execCmd("italic") }
                    ToolChip("U") { execCmd("underline") }
                    ToolChip("S") { execCmd("strikeThrough") }
                    ToolChip("• List") { execCmd("insertUnorderedList") }
                    ToolChip("1. List") { execCmd("insertOrderedList") }
                    ToolChip("Left") { execCmd("justifyLeft") }
                    ToolChip("Center") { execCmd("justifyCenter") }
                    ToolChip("Right") { execCmd("justifyRight") }
                    ToolChip("Link") { showLinkDialog = true }
                    ToolChip("Unlink") { execCmd("unlink") }
                    ToolChip("HR") { execCmd("insertHorizontalRule") }
                    ToolChip("BR") { insertHtml("<br />") }
                    ToolChip("More") { showMoreSheet = true }
                }

                OutlinedTextField(
                    value = customColorHex,
                    onValueChange = { customColorHex = it },
                    label = { Text("Color Hex", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolChip("Text") { execCmd("foreColor", customColorHex) }
                    ToolChip("Hilite") { execCmd("hiliteColor", customColorHex) }
                    ToolChip("Block Bg") { applyBlockStyle("backgroundColor", customColorHex) }
                    ToolChip("+Save Color") { onSaveColor(customColorHex) }
                }
                if (savedColors.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        savedColors.forEach { hex ->
                            val c = parseHexColorOrNull(hex) ?: p.sky
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(1.dp, p.borderStrong, CircleShape)
                                    .clickable {
                                        customColorHex = hex
                                        execCmd("foreColor", hex)
                                    }
                            )
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolChip("LH Tight") { applyBlockStyle("lineHeight", "1.0") }
                    ToolChip("LH Normal") { applyBlockStyle("lineHeight", "1.4") }
                    ToolChip("LH Relax") { applyBlockStyle("lineHeight", "1.8") }
                    ToolChip("Pad 0") { applyBlockStyle("padding", "0px") }
                    ToolChip("Pad 8") { applyBlockStyle("padding", "8px") }
                    ToolChip("Pad 16") { applyBlockStyle("padding", "16px") }
                    ToolChip("Pad 24") { applyBlockStyle("padding", "24px") }
                    ToolChip("Border Light") { applyBlockStyle("border", "1px solid #CBD5E1") }
                    ToolChip("Border Dark") { applyBlockStyle("border", "1px solid #1E293B") }
                    ToolChip("Border Accent") { applyBlockStyle("border", "1px solid #0EA5E9") }
                    ToolChip("No Border") { applyBlockStyle("border", "none") }
                    ToolChip("Rad 0") { applyBlockStyle("borderRadius", "0px") }
                    ToolChip("Rad 8") { applyBlockStyle("borderRadius", "8px") }
                    ToolChip("Rad 16") { applyBlockStyle("borderRadius", "16px") }
                    ToolChip("Image URL") { showImageDialog = true }
                    ToolChip("Upload Img") { imagePicker.launch("image/*") }
                    ToolChip("Img 50%") { webViewRef?.evaluateJavascript("resizeSelectedImg('50%');", null) }
                    ToolChip("Img 100%") { webViewRef?.evaluateJavascript("resizeSelectedImg('100%');", null) }
                    ToolChip("CTA Btn") { showCtaDialog = true }
                    ToolChip("Table") { showTableDialog = true }
                    ToolChip("+Row") { webViewRef?.evaluateJavascript("editTable('addRow');", null) }
                    ToolChip("-Row") { webViewRef?.evaluateJavascript("editTable('delRow');", null) }
                    ToolChip("+Col") { webViewRef?.evaluateJavascript("editTable('addCol');", null) }
                    ToolChip("-Col") { webViewRef?.evaluateJavascript("editTable('delCol');", null) }
                    ToolChip("Blocks") { showBlockDialog = true }
                    ToolChip("A11y Check") {
                        val wv = webViewRef
                        if (wv != null) {
                            wv.evaluateJavascript("ed.innerHTML") { raw ->
                                val currentHtml = runCatching {
                                    if (raw == null || raw == "null") htmlValue else JSONObject("{\"v\":$raw}").getString("v")
                                }.getOrDefault(htmlValue)
                                val issues = runA11yDiagnostics(currentHtml)
                                diagnosticOutput = if (issues.isEmpty()) "A11y check passed — no issues found." else issues.joinToString("\n• ", prefix = "A11y issues:\n• ")
                            }
                        } else {
                            val issues = runA11yDiagnostics(htmlValue)
                            diagnosticOutput = if (issues.isEmpty()) "A11y check passed — no issues found." else issues.joinToString("\n• ", prefix = "A11y issues:\n• ")
                        }
                    }
                    ToolChip("Email Check") {
                        val wv = webViewRef
                        if (wv != null) {
                            wv.evaluateJavascript("ed.innerHTML") { raw ->
                                val currentHtml = runCatching {
                                    if (raw == null || raw == "null") htmlValue else JSONObject("{\"v\":$raw}").getString("v")
                                }.getOrDefault(htmlValue)
                                val issues = runEmailHtmlDiagnostics(currentHtml)
                                diagnosticOutput = if (issues.isEmpty()) "Email HTML check passed." else issues.joinToString("\n• ", prefix = "Email compatibility notes:\n• ")
                            }
                        } else {
                            val issues = runEmailHtmlDiagnostics(htmlValue)
                            diagnosticOutput = if (issues.isEmpty()) "Email HTML check passed." else issues.joinToString("\n• ", prefix = "Email compatibility notes:\n• ")
                        }
                    }
                }
            }
        }
        }

        if (diagnosticOutput != null) {
            Surface(
                color = p.amber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, p.amber.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = diagnosticOutput!!,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = p.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { diagnosticOutput = null }) { Text("OK") }
                }
            }
        }

        val frameWidthMod = if (mobileWidth > 0) Modifier.width(mobileWidth.dp) else Modifier.fillMaxWidth()
        var isInlineWebLoading by remember(visualRenderKey) { mutableStateOf(true) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                .border(1.dp, p.borderStrong, RoundedCornerShape(10.dp))
                .padding(2.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            key(visualRenderKey) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            tag = VisualWebViewState(lastZoom = zoomPercent)
                            settings.javaScriptEnabled = true
                            settings.useWideViewPort = false
                            isFocusable = true
                            isFocusableInTouchMode = true
                            installSafeWebViewClient(
                                this,
                                onPageLoading = { l -> post { isInlineWebLoading = l } }
                            ) {
                                post { visualRenderKey++ }
                            }
                            setOnTouchListener { v, ev ->
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                false
                            }
                            val bridge = object {
                                @JavascriptInterface
                                fun onHtmlSync(updated: String) {
                                    post {
                                        lastSyncedFromWeb = updated
                                        hasUnsyncedEdits = false
                                        onHtmlChanged(updated)
                                        onToast("Visual edits synced")
                                    }
                                }

                                @JavascriptInterface
                                fun onDirtyChanged(dirty: Boolean) {
                                    post {
                                        if (hasUnsyncedEdits != dirty) {
                                            hasUnsyncedEdits = dirty
                                        }
                                    }
                                }
                            }
                            addJavascriptInterface(bridge, "AndroidBridge")
                            loadDataWithBaseURL(null, buildEditableHtmlPage(htmlValue, zoomPercent), "text/html", "UTF-8", null)
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        val st = (wv.tag as? VisualWebViewState) ?: VisualWebViewState(zoomPercent).also { wv.tag = it }
                        if (st.lastZoom != zoomPercent) {
                            st.lastZoom = zoomPercent
                            wv.evaluateJavascript("document.body.style.zoom='${zoomPercent}%';", null)
                        }
                        if (htmlValue != lastSyncedFromWeb && !hasUnsyncedEdits) {
                            lastSyncedFromWeb = htmlValue
                            wv.evaluateJavascript("var ed=document.getElementById('editor'); if(ed && document.activeElement!==ed){ ed.innerHTML=${JSONObject.quote(htmlValue)}; isDirty=false; }", null)
                        }
                    },
                    onRelease = { wv ->
                        safelyDestroyWebView(wv, "AndroidBridge")
                        if (webViewRef === wv) webViewRef = null
                    },
                    modifier = frameWidthMod.height(280.dp)
                )
            }
            if (isInlineWebLoading) {
                GlowProgressBar(
                    height = 2.5.dp,
                    color = p.sky,
                    trackColor = Color.Transparent,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "More formatting",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolChip("Pad 8") { applyBlockStyle("padding", "8px") }
                    ToolChip("Pad 16") { applyBlockStyle("padding", "16px") }
                    ToolChip("Border Light") { applyBlockStyle("border", "1px solid #CBD5E1") }
                    ToolChip("No Border") { applyBlockStyle("border", "none") }
                    ToolChip("Rad 8") { applyBlockStyle("borderRadius", "8px") }
                    ToolChip("Rad 16") { applyBlockStyle("borderRadius", "16px") }
                    ToolChip("Image URL") { showImageDialog = true }
                    ToolChip("Upload Img") { imagePicker.launch("image/*") }
                    ToolChip("Table") { showTableDialog = true }
                }
            }
        }
    }

    if (showExpandedEditor) {
        var modalWebView by remember { mutableStateOf<WebView?>(null) }
        var modalCrashKey by remember { mutableIntStateOf(0) }
        var modalDirty by remember { mutableStateOf(hasUnsyncedEdits) }
        var isModalWebLoading by remember(modalCrashKey) { mutableStateOf(true) }
        Dialog(
            onDismissRequest = { showExpandedEditor = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(
                color = p.surface1,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, p.borderStrong),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Visual Editor", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.textPrimary)
                            Text(
                                text = if (modalDirty) "Unsynced changes — tap Sync to save" else "Isolated mode · fast keyboard",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = if (modalDirty) p.amber else p.textMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactButton(
                                text = if (modalDirty) "Sync ★" else "Sync",
                                onClick = { modalWebView?.evaluateJavascript("syncBodyNow();", null) }
                            )
                            CompactOutlinedButton("Close", onClick = { showExpandedEditor = false })
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color.White, RoundedCornerShape(10.dp))
                            .border(1.dp, p.borderStrong, RoundedCornerShape(10.dp))
                            .padding(2.dp)
                    ) {
                        key(modalCrashKey) {
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.useWideViewPort = false
                                        isFocusable = true
                                        isFocusableInTouchMode = true
                                        installSafeWebViewClient(
                                            this,
                                            onPageLoading = { l -> post { isModalWebLoading = l } }
                                        ) {
                                            post { modalCrashKey++ }
                                        }
                                        val modalBridge = object {
                                            @JavascriptInterface
                                            fun onHtmlSync(updated: String) {
                                                post {
                                                    lastSyncedFromWeb = updated
                                                    hasUnsyncedEdits = false
                                                    modalDirty = false
                                                    onHtmlChanged(updated)
                                                    visualRenderKey++
                                                    onToast("Visual edits synced")
                                                }
                                            }

                                            @JavascriptInterface
                                            fun onDirtyChanged(dirty: Boolean) {
                                                post {
                                                    if (modalDirty != dirty) modalDirty = dirty
                                                }
                                            }
                                        }
                                        addJavascriptInterface(modalBridge, "AndroidBridge")
                                        loadDataWithBaseURL(null, buildEditableHtmlPage(expandedSeedHtml, zoomPercent), "text/html", "UTF-8", null)
                                        modalWebView = this
                                    }
                                },
                                onRelease = { wv ->
                                    safelyDestroyWebView(wv, "AndroidBridge")
                                    if (modalWebView === wv) modalWebView = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (isModalWebLoading) {
                            GlowProgressBar(
                                height = 2.5.dp,
                                color = p.sky,
                                trackColor = Color.Transparent,
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLinkDialog) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = p.surface1,
            title = { Text("Insert Link", color = p.textPrimary) },
            text = { OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { CompactButton("Apply", onClick = { execCmd("createLink", url); showLinkDialog = false }) },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text("Cancel") } }
        )
    }

    if (showImageDialog) {
        var imgUrl by remember { mutableStateOf("https://") }
        var altText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImageDialog = false },
            containerColor = p.surface1,
            title = { Text("Insert Image", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = imgUrl, onValueChange = { imgUrl = it }, label = { Text("Image URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = altText, onValueChange = { altText = it }, label = { Text("Alt Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                CompactButton("Insert", onClick = {
                    insertHtml("<img src=\"$imgUrl\" alt=\"$altText\" style=\"max-width:100%;height:auto;display:block;\" />")
                    showImageDialog = false
                })
            },
            dismissButton = { TextButton(onClick = { showImageDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCtaDialog) {
        var btnUrl by remember { mutableStateOf("https://") }
        var btnLabel by remember { mutableStateOf("View Demo") }
        AlertDialog(
            onDismissRequest = { showCtaDialog = false },
            containerColor = p.surface1,
            title = { Text("Email CTA Button", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = btnLabel, onValueChange = { btnLabel = it }, label = { Text("Button Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = btnUrl, onValueChange = { btnUrl = it }, label = { Text("Target URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                CompactButton("Insert CTA", onClick = {
                    val cta = """<table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:12px 0;"><tr><td style="border-radius:8px;background-color:#1D4ED8;"><a href="$btnUrl" style="display:inline-block;padding:12px 22px;font-family:sans-serif;font-size:14px;font-weight:bold;color:#FFFFFF;text-decoration:none;border-radius:8px;">$btnLabel</a></td></tr></table>"""
                    insertHtml(cta)
                    showCtaDialog = false
                })
            },
            dismissButton = { TextButton(onClick = { showCtaDialog = false }) { Text("Cancel") } }
        )
    }

    if (showTableDialog) {
        var rowsStr by remember { mutableStateOf("2") }
        var colsStr by remember { mutableStateOf("2") }
        AlertDialog(
            onDismissRequest = { showTableDialog = false },
            containerColor = p.surface1,
            title = { Text("Insert Table (1–10)", color = p.textPrimary) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rowsStr, onValueChange = { rowsStr = it.filter { c -> c.isDigit() } }, label = { Text("Rows") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = colsStr, onValueChange = { colsStr = it.filter { c -> c.isDigit() } }, label = { Text("Cols") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            },
            confirmButton = {
                CompactButton("Insert", onClick = {
                    val r = (rowsStr.toIntOrNull() ?: 2).coerceIn(1, 10)
                    val c = (colsStr.toIntOrNull() ?: 2).coerceIn(1, 10)
                    val sb = StringBuilder("<table style=\"width:100%;border-collapse:collapse;border:1px solid #CBD5E1;\">")
                    repeat(r) {
                        sb.append("<tr>")
                        repeat(c) { sb.append("<td style=\"border:1px solid #CBD5E1;padding:8px;\">Cell</td>") }
                        sb.append("</tr>")
                    }
                    sb.append("</table>")
                    insertHtml(sb.toString())
                    showTableDialog = false
                })
            },
            dismissButton = { TextButton(onClick = { showTableDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBlockDialog) {
        var newBlockName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            containerColor = p.surface1,
            title = { Text("Reusable Blocks", color = p.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Built-in blocks:", fontSize = 12.sp, color = p.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToolChip("Email Header") {
                            insertHtml("<div style=\"padding:14px 16px;background-color:#EFF2F7;border-radius:8px;font-weight:bold;\">{company} · Quick Note</div>")
                            showBlockDialog = false
                        }
                        ToolChip("Email Footer") {
                            insertHtml("<div style=\"margin-top:20px;padding-top:12px;border-top:1px solid #E2E8F0;font-size:12px;color:#5B667A;\">Reply \"no\" anytime if this isn't relevant.</div>")
                            showBlockDialog = false
                        }
                        ToolChip("Divider") {
                            insertHtml("<hr style=\"border:0;border-top:1px solid #CBD5E1;margin:16px 0;\" />")
                            showBlockDialog = false
                        }
                        ToolChip("Social Link") {
                            insertHtml("<p style=\"font-size:13px;\"><a href=\"https://linkedin.com\" style=\"color:#0EA5E9;\">LinkedIn</a> · <a href=\"https://x.com\" style=\"color:#0EA5E9;\">X</a></p>")
                            showBlockDialog = false
                        }
                    }
                    Divider()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = newBlockName, onValueChange = { newBlockName = it }, label = { Text("Save block name") }, singleLine = true, modifier = Modifier.weight(1f))
                        CompactButton("Save", onClick = { onSaveBlock(newBlockName, htmlValue); newBlockName = "" })
                    }
                    savedBlocks.forEach { blk ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(blk.name, modifier = Modifier.weight(1f).clickable { insertHtml(blk.html); showBlockDialog = false }, color = p.sky)
                            TextButton(onClick = { onDeleteBlock(blk.id) }) { Text("Del", color = p.error) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBlockDialog = false }) { Text("Close") } }
        )
    }
}

private fun buildEditableHtmlPage(initialHtml: String, zoomPercent: Int): String {
    val safeJson = JSONObject.quote(initialHtml)
    return """
        <!doctype html>
        <html>
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <style>
          body { margin:0; padding:12px; background:#ffffff; color:#111827; font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif; font-size:15px; line-height:1.55; zoom:${zoomPercent}%; }
          #editor { min-height:240px; outline:none; }
          img { max-width:100%; height:auto; }
          table { border-collapse:collapse; }
        </style>
        </head>
        <body>
        <div id="editor" contenteditable="true"></div>
        <script>
          var ed = document.getElementById('editor');
          ed.innerHTML = $safeJson;
          var isDirty = false;
          function markDirty(){
            if(!isDirty){
              isDirty = true;
              if(window.AndroidBridge && window.AndroidBridge.onDirtyChanged){
                window.AndroidBridge.onDirtyChanged(true);
              }
            }
          }
          function syncBodyNow(){
            isDirty = false;
            if(window.AndroidBridge && window.AndroidBridge.onHtmlSync){
              window.AndroidBridge.onHtmlSync(ed.innerHTML);
            }
          }
          ed.addEventListener('input', function(){
            markDirty();
          });
          ed.addEventListener('paste', function(e){
            var html = e.clipboardData && e.clipboardData.getData('text/html');
            if(html){
              e.preventDefault();
              var tpl = document.createElement('template');
              tpl.innerHTML = html;
              tpl.content.querySelectorAll('script,iframe,object,embed,form,meta,link,base').forEach(function(n){n.remove();});
              tpl.content.querySelectorAll('*').forEach(function(n){
                for(var i=n.attributes.length-1;i>=0;i--){
                  var an = n.attributes[i].name.toLowerCase();
                  if(an.startsWith('on')) n.removeAttribute(n.attributes[i].name);
                }
              });
              document.execCommand('insertHTML', false, tpl.innerHTML);
            }
            markDirty();
          });
          function insertHtmlFragment(h){
            ed.focus();
            document.execCommand('insertHTML', false, h);
            markDirty();
          }
          function styleSelectedBlock(prop, val){
            var sel = window.getSelection();
            var node = sel && sel.anchorNode ? (sel.anchorNode.nodeType === 1 ? sel.anchorNode : sel.anchorNode.parentElement) : ed.firstElementChild;
            while(node && node !== ed && !/^(P|DIV|H1|H2|H3|BLOCKQUOTE|TD|LI)$/.test(node.tagName)){
              node = node.parentElement;
            }
            if(node && node !== ed){
              node.style[prop] = val;
              markDirty();
            }
          }
          function resizeSelectedImg(w){
            var imgs = ed.querySelectorAll('img');
            if(imgs.length){
              imgs[imgs.length - 1].style.width = w;
              markDirty();
            }
          }
          function editTable(action){
            var sel = window.getSelection();
            var node = sel && sel.anchorNode ? (sel.anchorNode.nodeType === 1 ? sel.anchorNode : sel.anchorNode.parentElement) : null;
            var td = node ? node.closest('td,th') : null;
            var tr = td ? td.parentElement : null;
            var table = tr ? tr.closest('table') : null;
            if(!table) return;
            var colIdx = td ? td.cellIndex : 0;
            if(action === 'addRow'){
              var nr = table.insertRow(tr.rowIndex + 1);
              for(var i=0;i<tr.cells.length;i++){
                var c = nr.insertCell(i);
                c.style.cssText = td.style.cssText;
                c.innerText = 'Cell';
              }
            } else if(action === 'delRow' && table.rows.length > 1){
              table.deleteRow(tr.rowIndex);
            } else if(action === 'addCol'){
              for(var r=0;r<table.rows.length;r++){
                var nc = table.rows[r].insertCell(colIdx + 1);
                nc.style.cssText = td.style.cssText;
                nc.innerText = 'Cell';
              }
            } else if(action === 'delCol' && tr.cells.length > 1){
              for(var r2=0;r2<table.rows.length;r2++){
                table.rows[r2].deleteCell(colIdx);
              }
            }
            markDirty();
          }
        </script>
        </body>
        </html>
    """.trimIndent()
}

private fun runA11yDiagnostics(html: String): List<String> {
    val issues = mutableListOf<String>()
    val imgRe = Regex("<img\\b([^>]*)>", RegexOption.IGNORE_CASE)
    for (m in imgRe.findAll(html)) {
        if (!m.groupValues[1].contains("alt=", ignoreCase = true)) {
            issues.add("Image missing alt=\"...\" description")
        }
    }
    if (Regex(">\\s*(click here|here|read more)\\s*<", RegexOption.IGNORE_CASE).containsMatchIn(html)) {
        issues.add("Vague link text detected (e.g. \"click here\") — use descriptive link text")
    }
    if (Regex("<h3", RegexOption.IGNORE_CASE).containsMatchIn(html) && !Regex("<h2", RegexOption.IGNORE_CASE).containsMatchIn(html) && Regex("<h1", RegexOption.IGNORE_CASE).containsMatchIn(html)) {
        issues.add("Skipped heading level (H1 → H3 without H2)")
    }
    return issues
}

private fun runEmailHtmlDiagnostics(html: String): List<String> {
    val issues = mutableListOf<String>()
    if (html.contains("src=\"data:", ignoreCase = true)) {
        issues.add("Embedded data: image found — Gmail/Outlook often strip base64 images; prefer hosted HTTPS URLs")
    }
    if (Regex("display\\s*:\\s*(flex|grid)", RegexOption.IGNORE_CASE).containsMatchIn(html)) {
        issues.add("CSS flex/grid has weak email client support — prefer presentation tables")
    }
    if (Regex("position\\s*:\\s*(absolute|fixed)", RegexOption.IGNORE_CASE).containsMatchIn(html)) {
        issues.add("CSS position:absolute/fixed is stripped by Gmail")
    }
    if (html.contains("background-image", ignoreCase = true)) {
        issues.add("CSS background-image is unsupported in several Outlook clients")
    }
    if (Regex("<table(?![^>]*role=[\"']presentation[\"'])", RegexOption.IGNORE_CASE).containsMatchIn(html)) {
        issues.add("Layout table without role=\"presentation\"")
    }
    return issues
}
