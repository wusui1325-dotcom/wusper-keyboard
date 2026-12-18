package com.wusper.keyboard.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.BorderClear
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Height
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SpaceBar
import androidx.compose.material.icons.outlined.SwipeUp
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wusper.keyboard.data.KeyboardPrefs
import com.wusper.keyboard.data.SnippetStore
import com.wusper.keyboard.data.ThemeMode
import com.wusper.keyboard.data.UserDictStore
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = KeyboardPrefs(this)
        val snippetStore = SnippetStore(this)
        val userDictStore = UserDictStore(this)
        setContent {
            WusperKeyboardApp(prefs, snippetStore, userDictStore)
        }
    }
}

private data class HelpDialogData(val title: String, val message: String)

@Composable
private fun WusperKeyboardApp(
    prefs: KeyboardPrefs,
    snippetStore: SnippetStore,
    userDictStore: UserDictStore,
) {
    val context = LocalContext.current
    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val paper = if (dark) Color(0xFF141619) else Color(0xFFF6F8FA)
    val surface = if (dark) Color(0xFF1D2025) else Color(0xFFFFFFFF)
    val ink = if (dark) Color(0xFFECEDF0) else Color(0xFF16181C)
    val mute = if (dark) Color(0xFF939AA6) else Color(0xFF606773)
    val line = if (dark) Color(0xFF2C313A) else Color(0xFFE3E7EE)
    val accent = if (dark) Color(0xFF4C8BF5) else Color(0xFF145AE0)

    val colorScheme = if (dark) {
        darkColorScheme(
            primary = accent,
            background = paper,
            surface = surface,
            onPrimary = Color.White,
            onBackground = ink,
            onSurface = ink,
        )
    } else {
        lightColorScheme(
            primary = accent,
            background = paper,
            surface = surface,
            onPrimary = Color.White,
            onBackground = ink,
            onSurface = ink,
        )
    }

    var isEnabled by remember { mutableStateOf(checkImeEnabled(context)) }
    var isSelected by remember { mutableStateOf(checkImeSelected(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isEnabled = checkImeEnabled(context)
                isSelected = checkImeSelected(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var borderless by remember { mutableStateOf(prefs.borderlessMode) }
    var splitMode by remember { mutableStateOf(prefs.splitMode) }
    var nextWordPred by remember { mutableStateOf(prefs.nextWordPrediction) }
    var simplifiedOut by remember { mutableStateOf(prefs.simplifiedOutput) }
    var showSecondary by remember { mutableStateOf(prefs.showSecondaryHint) }
    var keyPopup by remember { mutableStateOf(prefs.keyPopupPreview) }
    var heightScale by remember { mutableFloatStateOf(prefs.keyboardHeightScale) }
    var horizPad by remember { mutableIntStateOf(prefs.horizontalPaddingDp) }

    var swipeUpSymbol by remember { mutableStateOf(prefs.swipeUpSymbol) }
    var longPressSymbol by remember { mutableStateOf(prefs.longPressSymbol) }
    var spacebarCursor by remember { mutableStateOf(prefs.spacebarCursorControl) }
    var backspaceSwipe by remember { mutableStateOf(prefs.backspaceSwipeDelete) }
    var autoPair by remember { mutableStateOf(prefs.autoPairBrackets) }

    var fuzzyPinyin by remember { mutableStateOf(prefs.fuzzyPinyin) }
    var userLearning by remember { mutableStateOf(prefs.userDictionaryLearning) }
    var autoCap by remember { mutableStateOf(prefs.autoCapEnglish) }
    var doubleSpace by remember { mutableStateOf(prefs.doubleSpacePeriod) }
    var haptic by remember { mutableStateOf(prefs.hapticFeedback) }

    var testText by remember { mutableStateOf("") }
    var learnedCount by remember { mutableIntStateOf(userDictStore.entryCount()) }
    var snippets by remember { mutableStateOf(snippetStore.getAll()) }
    var showAddSnippet by remember { mutableStateOf(false) }
    var helpDialog by remember { mutableStateOf<HelpDialogData?>(null) }

    MaterialTheme(colorScheme = colorScheme) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(paper)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Keyboard,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Wusper Keyboard",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ink,
                    )
                }
                val statusLabel = when {
                    isSelected -> "使用中"
                    isEnabled -> "已啟用"
                    else -> "未啟用"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) accent else line)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) Color.White else ink,
                    )
                }
            }

            // Setup actions + Test box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(surface)
                    .border(1.dp, line, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("啟用鍵盤", fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, line),
                    ) {
                        Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("切換輸入法", fontSize = 14.sp, color = ink)
                    }
                }

                OutlinedTextField(
                    value = testText,
                    onValueChange = { testText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("點此試打測試", color = mute, fontSize = 14.sp) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                )
            }

            // Section 1: 外觀與佈局
            SectionCard(title = "外觀", surface = surface, line = line, mute = mute) {
                ToggleRow(
                    icon = Icons.Outlined.BorderClear,
                    label = "無框模式",
                    checked = borderless,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        borderless = it
                        prefs.borderlessMode = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("無框模式", "隱藏按鍵外框，僅保留空白鍵與確認鍵膠囊，呈現平板極簡視覺。關閉後可恢復有框按鍵。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Keyboard,
                    label = "分體鍵盤",
                    checked = splitMode,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        splitMode = it
                        prefs.splitMode = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("分體鍵盤", "在寬螢幕平板自動將鍵盤左右分開，方便雙手握持時用拇指打字。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                // Theme selector row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Palette, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("主題", fontSize = 15.sp, color = ink)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (m in ThemeMode.entries) {
                            val active = themeMode == m
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) accent else paper)
                                    .border(1.dp, if (active) accent else line, RoundedCornerShape(8.dp))
                                    .clickable {
                                        themeMode = m
                                        prefs.themeMode = m
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = m.label,
                                    fontSize = 12.sp,
                                    color = if (active) Color.White else ink,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Code,
                    label = "右上角副符號",
                    checked = showSecondary,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        showSecondary = it
                        prefs.showSecondaryHint = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("右上角副符號", "在字母鍵右上角顯示可上滑或長按輸入的標點與符號提示。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.TouchApp,
                    label = "按鍵預覽",
                    checked = keyPopup,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        keyPopup = it
                        prefs.keyPopupPreview = it
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                SliderRow(
                    icon = Icons.Outlined.Height,
                    label = "鍵盤高度",
                    valueLabel = "${(heightScale * 100).roundToInt()}%",
                    value = heightScale,
                    range = 0.80f..1.25f,
                    ink = ink,
                    mute = mute,
                    accent = accent,
                    onChange = {
                        heightScale = it
                        prefs.keyboardHeightScale = it
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                SliderRow(
                    icon = Icons.Outlined.Tune,
                    label = "左右留白",
                    valueLabel = "${horizPad}dp",
                    value = horizPad.toFloat(),
                    range = 0f..48f,
                    ink = ink,
                    mute = mute,
                    accent = accent,
                    onChange = {
                        horizPad = it.roundToInt()
                        prefs.horizontalPaddingDp = horizPad
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("左右留白", "為大尺寸平板增加兩側內距，避免邊緣誤觸並提升雙手打字舒適度。")
                    },
                )
            }

            // Section 2: 手勢與效率
            SectionCard(title = "手勢與效率", surface = surface, line = line, mute = mute) {
                ToggleRow(
                    icon = Icons.Outlined.SwipeUp,
                    label = "上滑快輸符號",
                    checked = swipeUpSymbol,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        swipeUpSymbol = it
                        prefs.swipeUpSymbol = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("上滑快輸符號", "按住任一字母鍵向上輕滑，即可直接輸入右上角標示的符號，比長按更快。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.TouchApp,
                    label = "長按輸入符號",
                    checked = longPressSymbol,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        longPressSymbol = it
                        prefs.longPressSymbol = it
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.SpaceBar,
                    label = "空白鍵移游標",
                    checked = spacebarCursor,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        spacebarCursor = it
                        prefs.spacebarCursorControl = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("空白鍵移游標", "在空白鍵上左右滑動即可精準移動文字游標。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Backspace,
                    label = "退格左滑刪詞",
                    checked = backspaceSwipe,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        backspaceSwipe = it
                        prefs.backspaceSwipeDelete = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("退格左滑刪詞", "從退格鍵向左滑動可一次刪除整個詞語，頂部會出現一鍵「復原」按鈕。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Code,
                    label = "自動配對括號",
                    checked = autoPair,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        autoPair = it
                        prefs.autoPairBrackets = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("自動配對括號", "輸入 ( [ { 「 『 《 時自動補齊右括號並將游標移至中間。")
                    },
                )
            }

            // Section 3: 詞庫與輸入
            SectionCard(title = "詞庫與輸入", surface = surface, line = line, mute = mute) {
                ToggleRow(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "聯想詞預測",
                    checked = nextWordPred,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        nextWordPred = it
                        prefs.nextWordPrediction = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("聯想詞預測", "選字後依上下文與個人習慣自動推薦下一個常用詞。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Translate,
                    label = "簡體輸出",
                    checked = simplifiedOut,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        simplifiedOut = it
                        prefs.simplifiedOutput = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("簡體輸出", "預設輸出繁體中文；開啟後可即時轉為簡體中文輸出。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Translate,
                    label = "模糊音",
                    checked = fuzzyPinyin,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        fuzzyPinyin = it
                        prefs.fuzzyPinyin = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("模糊音", "自動容錯 z/zh、c/ch、s/sh、n/l、f/h 及 an/ang、en/eng、in/ing 拼寫。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "本地自學習",
                    checked = userLearning,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        userLearning = it
                        prefs.userDictionaryLearning = it
                    },
                    onHelp = {
                        helpDialog = HelpDialogData("本地自學習", "記住常用繁體詞彙與英文詞頻以提升排序；資料僅存於本機，絕不上傳。")
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Keyboard,
                    label = "英文句首大寫",
                    checked = autoCap,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        autoCap = it
                        prefs.autoCapEnglish = it
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.SpaceBar,
                    label = "連按空白轉句號",
                    checked = doubleSpace,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        doubleSpace = it
                        prefs.doubleSpacePeriod = it
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                ToggleRow(
                    icon = Icons.Outlined.Vibration,
                    label = "按鍵震動",
                    checked = haptic,
                    ink = ink,
                    accent = accent,
                    onChecked = {
                        haptic = it
                        prefs.hapticFeedback = it
                    },
                )
                HorizontalDivider(color = line, thickness = 0.7.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("已學習詞條：$learnedCount", fontSize = 15.sp, color = ink)
                    }
                    TextButton(
                        onClick = {
                            userDictStore.clearAll()
                            learnedCount = 0
                        },
                    ) {
                        Text("清除", color = accent, fontSize = 14.sp)
                    }
                }
            }

            // Section 4: 常用語
            SectionCard(title = "常用語", surface = surface, line = line, mute = mute) {
                for ((idx, item) in snippets.withIndex()) {
                    if (idx > 0) HorizontalDivider(color = line, thickness = 0.7.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = mute, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = ink)
                            Text(item.content, fontSize = 13.sp, color = mute, maxLines = 1)
                        }
                        TextButton(
                            onClick = {
                                snippetStore.delete(item.id)
                                snippets = snippetStore.getAll()
                            },
                        ) {
                            Text("刪除", color = mute, fontSize = 13.sp)
                        }
                    }
                }
                HorizontalDivider(color = line, thickness = 0.7.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAddSnippet = true }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+ 新增常用語", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        // Help Dialog
        helpDialog?.let { info ->
            AlertDialog(
                onDismissRequest = { helpDialog = null },
                title = { Text(info.title, fontWeight = FontWeight.SemiBold) },
                text = { Text(info.message, fontSize = 14.sp) },
                confirmButton = {
                    TextButton(onClick = { helpDialog = null }) {
                        Text("知道了")
                    }
                },
            )
        }

        // Add Snippet Dialog
        if (showAddSnippet) {
            var newLabel by remember { mutableStateOf("") }
            var newContent by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showAddSnippet = false },
                title = { Text("新增常用語", fontWeight = FontWeight.SemiBold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = newLabel,
                            onValueChange = { newLabel = it },
                            placeholder = { Text("標題（可留空）") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = newContent,
                            onValueChange = { newContent = it },
                            placeholder = { Text("完整內容") },
                            maxLines = 4,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (newContent.isNotBlank()) {
                                snippetStore.add(newLabel, newContent)
                                snippets = snippetStore.getAll()
                                showAddSnippet = false
                            }
                        },
                    ) {
                        Text("儲存")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddSnippet = false }) {
                        Text("取消")
                    }
                },
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    surface: Color,
    line: Color,
    mute: Color,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = mute,
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(surface)
                .border(1.dp, line, RoundedCornerShape(14.dp)),
        ) {
            content()
        }
    }
}

@Composable
private fun HelpCircleButton(onClick: () -> Unit, tint: Color) {
    Box(
        modifier = Modifier
            .padding(start = 6.dp)
            .size(20.dp)
            .clip(CircleShape)
            .border(1.dp, tint.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "?", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tint)
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    ink: Color,
    accent: Color,
    onChecked: (Boolean) -> Unit,
    onHelp: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(label, fontSize = 15.sp, color = ink)
            if (onHelp != null) {
                HelpCircleButton(onClick = onHelp, tint = ink.copy(alpha = 0.65f))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(checkedTrackColor = accent),
        )
    }
}

@Composable
private fun SliderRow(
    icon: ImageVector,
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    ink: Color,
    mute: Color,
    accent: Color,
    onChange: (Float) -> Unit,
    onHelp: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(label, fontSize = 15.sp, color = ink)
                if (onHelp != null) {
                    HelpCircleButton(onClick = onHelp, tint = ink.copy(alpha = 0.65f))
                }
            }
            Text(valueLabel, fontSize = 13.sp, color = mute)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
        )
    }
}

private fun checkImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return false
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
}

private fun checkImeSelected(context: Context): Boolean {
    val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: return false
    return current.startsWith(context.packageName + "/")
}
