package com.jaswanth.panda

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jaswanth.panda.ui.MainUiState
import com.jaswanth.panda.ui.MainViewModel
import com.jaswanth.panda.ui.theme.PandaEmberTheme
import com.jaswanth.panda.ui.theme.PandaIcons
import com.jaswanth.panda.ui.theme.PandaMascotIcon
import com.jaswanth.panda.ui.theme.PandaTheme

private enum class PandaSubScreen {
    MAIN,
    TEACH_MODE,
    ACCESSIBILITY_SETUP
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleStartWakeWord(intent)
        setContent {
            PandaEmberTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PandaVoiceScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleStartWakeWord(intent)
    }

    private fun handleStartWakeWord(intent: Intent?) {
        if (intent?.getBooleanExtra("start_wake_word", false) == true) {
            viewModel.restartWakeWord()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAccessibilityStatus()
        viewModel.refreshOverlayPermission()
    }
}

@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) <= 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
private fun rememberIsAppVisible(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isVisible by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isVisible = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isVisible = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isVisible
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PandaVoiceScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val reduceMotion = rememberReduceMotion()
    val isAppVisible = rememberIsAppVisible()

    var activeScreen by remember { mutableStateOf(PandaSubScreen.MAIN) }
    var showVoiceSetupSheet by remember { mutableStateOf(false) }
    var showDeveloperTools by remember { mutableStateOf(false) }
    var showPrivacyAudit by remember { mutableStateOf(false) }

    BackHandler(enabled = activeScreen != PandaSubScreen.MAIN) {
        activeScreen = PandaSubScreen.MAIN
    }

    val hasSpeechLab = remember {
        val intent = Intent("com.jaswanth.panda.ACTION_SPEECH_LAB").apply {
            setPackage(context.packageName)
        }
        context.packageManager.resolveActivity(intent, 0) != null
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (isGranted) {
            viewModel.initializeEngine()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Notification permission granted */ }

    LaunchedEffect(Unit) {
        if (!hasAudioPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.refreshAccessibilityStatus()
        viewModel.refreshOverlayPermission()
    }

    when (activeScreen) {
        PandaSubScreen.MAIN -> {
            MainVoiceContent(
                uiState = uiState,
                viewModel = viewModel,
                hasSpeechLab = hasSpeechLab,
                reduceMotion = reduceMotion,
                isAppVisible = isAppVisible,
                showPrivacyAudit = showPrivacyAudit,
                onTogglePrivacyAudit = { showPrivacyAudit = !showPrivacyAudit },
                showDeveloperTools = showDeveloperTools,
                onToggleDeveloperTools = { showDeveloperTools = !showDeveloperTools },
                onOpenVoiceSetup = { showVoiceSetupSheet = true },
                onOpenTeachMode = { activeScreen = PandaSubScreen.TEACH_MODE },
                onOpenAccessibilitySetup = { activeScreen = PandaSubScreen.ACCESSIBILITY_SETUP }
            )
        }

        PandaSubScreen.TEACH_MODE -> {
            TeachModeSubScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { activeScreen = PandaSubScreen.MAIN }
            )
        }

        PandaSubScreen.ACCESSIBILITY_SETUP -> {
            AccessibilitySetupSubScreen(
                uiState = uiState,
                onBack = { activeScreen = PandaSubScreen.MAIN }
            )
        }
    }

    if (showVoiceSetupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showVoiceSetupSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            VoiceSetupSheetContent(
                uiState = uiState,
                viewModel = viewModel,
                reduceMotion = reduceMotion,
                onClose = { showVoiceSetupSheet = false }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainVoiceContent(
    uiState: MainUiState,
    viewModel: MainViewModel,
    hasSpeechLab: Boolean,
    reduceMotion: Boolean,
    isAppVisible: Boolean,
    showPrivacyAudit: Boolean,
    onTogglePrivacyAudit: () -> Unit,
    showDeveloperTools: Boolean,
    onToggleDeveloperTools: () -> Unit,
    onOpenVoiceSetup: () -> Unit,
    onOpenTeachMode: () -> Unit,
    onOpenAccessibilitySetup: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val statusText = if (uiState.statusArgs.isNotEmpty()) {
        stringResource(uiState.statusResId, *uiState.statusArgs.toTypedArray())
    } else {
        stringResource(uiState.statusResId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Compact Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Surface(
                shape = CircleShape,
                color = PandaTheme.semantic.successContainer,
                contentColor = PandaTheme.semantic.onSuccessContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = PandaIcons.CloudOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.offline_badge),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        // Voice Engine Hero & Primary Mic Action
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Refined Panda Status Pill
            Surface(
                shape = CircleShape,
                color = if (uiState.isListening) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (uiState.isListening) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PandaMascotIcon(
                        isListening = uiState.isListening,
                        size = 26.dp
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isListening) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Prominent Circular Microphone Action
            MicActionButton(
                isReady = uiState.isReady,
                isListening = uiState.isListening,
                reduceMotion = reduceMotion,
                isAppVisible = isAppVisible,
                onClick = { viewModel.onMicToggled() }
            )

            // Prompt & Subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (uiState.isListening) {
                        stringResource(R.string.mic_listening)
                    } else {
                        stringResource(R.string.mic_tap_to_listen)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (uiState.isListening) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.Center
                )
                if (uiState.isListening) {
                    Text(
                        text = stringResource(R.string.mic_listening_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Concise Status Indicators
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatusPill(
                    icon = PandaIcons.Shield,
                    label = if (uiState.isWakeWordEnabled) {
                        stringResource(R.string.wake_word_status_active)
                    } else {
                        stringResource(R.string.wake_word_status_inactive)
                    }
                )
                StatusPill(
                    icon = PandaIcons.Accessibility,
                    label = stringResource(
                        if (uiState.isAccessibilityEnabled) {
                            R.string.accessibility_status_enabled
                        } else {
                            R.string.accessibility_status_disabled
                        }
                    ),
                    onClick = if (!uiState.isAccessibilityEnabled) onOpenAccessibilitySetup else null
                )
            }
        }

        // Recognized Speech / Action Feedback Card
        if (uiState.heardText.isNotBlank() || uiState.isListening) {
            EmberCard(
                borderColor = if (uiState.isListening) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (uiState.isListening) {
                            stringResource(R.string.mic_listening)
                        } else {
                            stringResource(R.string.label_heard)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isListening) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = stringResource(
                            if (uiState.isGrammarEnabled) {
                                R.string.status_grammar_restricted
                            } else {
                                R.string.status_grammar_open
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (uiState.heardText.isNotBlank()) {
                    Text(
                        text = uiState.heardText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Wake Word Stopped One-Tap Restart Banner (relevant only when stopped)
        if (uiState.isWakeWordStopped) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.wake_word_restart_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = stringResource(R.string.wake_word_restart_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Button(
                        onClick = { viewModel.restartWakeWord() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.btn_restart_wake_word))
                    }
                }
            }
        }

        // Accessibility Setup Card (relevant only when disabled)
        if (!uiState.isAccessibilityEnabled) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = PandaTheme.semantic.warningContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = PandaIcons.Accessibility,
                            contentDescription = null,
                            tint = PandaTheme.semantic.onWarningContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.onboarding_accessibility_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = PandaTheme.semantic.onWarningContainer
                            )
                            Text(
                                text = stringResource(R.string.onboarding_accessibility_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = PandaTheme.semantic.onWarningContainer
                            )
                        }
                    }
                    Button(
                        onClick = onOpenAccessibilitySetup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.open_accessibility_settings))
                    }
                }
            }
        }

        // Overlay Permission Onboarding Card (relevant only when missing)
        if (!uiState.hasOverlayPermission) {
            EmberCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text(
                    text = stringResource(R.string.onboarding_overlay_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.onboarding_overlay_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        context.startActivity(intent)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(text = stringResource(R.string.btn_grant_overlay))
                }
                Text(
                    text = stringResource(R.string.onboarding_hyperos_popup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { openHyperOsPopupSettings(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(text = stringResource(R.string.btn_open_hyperos_popup))
                }
            }
        }

        // Collapsed Voice Setup Summary Card
        val voiceSetupSummary = buildVoiceSetupSummary(uiState)
        ActionRowCard(
            icon = PandaIcons.Tune,
            iconTint = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.voice_setup_title),
            subtitle = voiceSetupSummary,
            trailingIcon = PandaIcons.ExpandMore,
            onClick = onOpenVoiceSetup
        )

        // Teach Mode Entry Card
        ActionRowCard(
            icon = PandaIcons.TouchApp,
            iconTint = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.teach_title),
            subtitle = stringResource(R.string.teach_desc),
            trailingIcon = PandaIcons.ChevronRight,
            onClick = onOpenTeachMode
        )

        // Privacy & Transparency Card (Expandable Audit)
        EmberCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onTogglePrivacyAudit),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = PandaIcons.Shield,
                    contentDescription = null,
                    tint = PandaTheme.semantic.onSuccessContainer,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.privacy_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.privacy_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (showPrivacyAudit) PandaIcons.ExpandLess else PandaIcons.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = showPrivacyAudit,
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140)) + shrinkVertically(tween(160))
            ) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.privacy_perms_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    for (perm in viewModel.privacyManager.getDeclaredPermissions()) {
                        Text(
                            text = "• ${perm.title}: ${perm.purpose}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = stringResource(R.string.privacy_storage_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    for (storage in viewModel.privacyManager.getStoredDataDescription()) {
                        Text(
                            text = "• ${storage.first}: ${storage.second}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.privacy_pause_logging),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.privacy_pause_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.isLoggingPaused,
                            onCheckedChange = { viewModel.toggleLoggingPaused(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }

                    Text(
                        text = "${stringResource(R.string.privacy_audit_title)} (${uiState.activityLogs.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.privacy_audit_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (uiState.activityLogs.isEmpty()) {
                        Text(
                            text = stringResource(R.string.privacy_audit_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (entry in uiState.activityLogs.take(15)) {
                                    Text(
                                        text = "${entry.timestamp} | ${entry.actionName} (${entry.details})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { viewModel.clearAllLogs() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.privacy_clear_all))
                        }
                    }
                }
            }
        }

        // Collapsed Developer Tools / Diagnostics Section (debug builds)
        if (hasSpeechLab) {
            EmberCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onToggleDeveloperTools),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = PandaIcons.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.developer_tools_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.developer_tools_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (showDeveloperTools) PandaIcons.ExpandLess else PandaIcons.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = showDeveloperTools,
                    enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180)) + expandVertically(tween(220)),
                    exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140)) + shrinkVertically(tween(160))
                ) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent("com.jaswanth.panda.ACTION_SPEECH_LAB").apply {
                                        setPackage(context.packageName)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.debug_speech_lab_title))
                        }

                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent("com.jaswanth.panda.ACTION_BENCHMARK").apply {
                                        setPackage(context.packageName)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.benchmark_btn_open))
                        }

                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent("com.jaswanth.panda.ACTION_WAKE_LAB").apply {
                                        setPackage(context.packageName)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(text = stringResource(R.string.wake_lab_btn_open))
                        }
                    }
                }
            }
        }

        // Idle Hints Card
        EmberCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                text = stringResource(R.string.label_idle_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MicActionButton(
    isReady: Boolean,
    isListening: Boolean,
    reduceMotion: Boolean,
    isAppVisible: Boolean,
    onClick: () -> Unit
) {
    val shouldAnimateRing = isListening && isAppVisible && !reduceMotion
    val containerColor by animateColorAsState(
        targetValue = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary,
        animationSpec = if (reduceMotion) snap() else tween(180),
        label = "mic_color"
    )
    val scale by animateFloatAsState(
        targetValue = if (isListening && !reduceMotion) 1.04f else 1.0f,
        animationSpec = if (reduceMotion) snap() else tween(180),
        label = "mic_scale"
    )
    val micCd = stringResource(if (isListening) R.string.cd_mic_stop else R.string.cd_mic_start)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(140.dp)
    ) {
        if (shouldAnimateRing) {
            val infiniteTransition = rememberInfiniteTransition(label = "listening_ring")
            val ringProgress by infiniteTransition.animateFloat(
                initialValue = 0.85f,
                targetValue = 1.15f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ring_scale"
            )
            val ringAlpha by infiniteTransition.animateFloat(
                initialValue = 0.65f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "ring_alpha"
            )
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .graphicsLayer {
                        scaleX = ringProgress
                        scaleY = ringProgress
                        alpha = ringAlpha
                    }
                    .border(2.dp, PandaTheme.semantic.emberAccent, CircleShape)
            )
        } else if (isListening) {
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .border(2.dp, PandaTheme.semantic.emberSoft, CircleShape)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(112.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    if (isReady) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .clickable(enabled = isReady, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = micCd }
        ) {
            Icon(
                imageVector = if (isListening) PandaIcons.StopSquare else PandaIcons.Mic,
                contentDescription = null,
                tint = if (isReady) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceSetupSheetContent(
    uiState: MainUiState,
    viewModel: MainViewModel,
    reduceMotion: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showDroppedWords by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.voice_setup_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.voice_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val closeCd = stringResource(R.string.cd_close_voice_setup)
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = closeCd }
            ) {
                Icon(
                    imageVector = PandaIcons.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Command Language Pack
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.language_selection_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "en" to R.string.lang_en,
                    "te-tenglish" to R.string.lang_te,
                    "hi" to R.string.lang_hi
                ).forEach { (langKey, labelRes) ->
                    val selected = uiState.selectedLanguage == langKey
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setLanguage(langKey) },
                        label = { Text(text = stringResource(labelRes)) },
                        colors = emberChipColors(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Speech Model
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_speech_model),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "model-en-us" to R.string.model_us_english,
                    "model-en-in" to R.string.model_indian_english,
                    "model-hi" to R.string.model_hindi
                ).forEach { (modelKey, labelRes) ->
                    val selected = uiState.currentModel == modelKey
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.switchModel(modelKey) },
                        label = { Text(text = stringResource(labelRes)) },
                        colors = emberChipColors(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Restricted Grammar Toggle
        SettingSwitchRow(
            title = stringResource(R.string.settings_grammar_toggle),
            description = stringResource(R.string.settings_grammar_desc),
            checked = uiState.isGrammarEnabled,
            onCheckedChange = { viewModel.setGrammarEnabled(it) }
        )

        // Wake Word Toggle & Sensitivity
        SettingSwitchRow(
            title = stringResource(R.string.wake_word_toggle),
            description = stringResource(R.string.wake_word_desc),
            checked = uiState.isWakeWordEnabled,
            onCheckedChange = { viewModel.toggleWakeWord(it) }
        )

        if (uiState.isWakeWordEnabled) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.wake_sensitivity_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "low" to R.string.wake_sensitivity_low,
                            "medium" to R.string.wake_sensitivity_med,
                            "high" to R.string.wake_sensitivity_high
                        ).forEach { (level, labelRes) ->
                            FilterChip(
                                selected = uiState.wakeSensitivity == level,
                                onClick = { viewModel.setWakeSensitivity(level) },
                                label = { Text(text = stringResource(labelRes)) },
                                colors = emberChipColors(),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Panda Popup Overlay Toggle & Size
        SettingSwitchRow(
            title = stringResource(R.string.popup_toggle),
            description = stringResource(R.string.popup_desc),
            checked = uiState.isPopupEnabled,
            onCheckedChange = { viewModel.setPopupEnabled(it) }
        )

        if (uiState.isPopupEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.popup_size_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "small" to R.string.popup_size_small,
                        "medium" to R.string.popup_size_medium,
                        "large" to R.string.popup_size_large
                    ).forEach { (sizeKey, labelRes) ->
                        FilterChip(
                            selected = uiState.popupSize == sizeKey,
                            onClick = { viewModel.setPopupSize(sizeKey) },
                            label = { Text(text = stringResource(labelRes)) },
                            colors = emberChipColors(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // HyperOS Background Optimization (accessible here when wake word is enabled)
        if (uiState.isWakeWordEnabled) {
            HyperOsBackgroundCard(context = context)
        }

        // Dropped words expandable summary
        if (uiState.droppedWords.isNotEmpty()) {
            val baseSummary = stringResource(R.string.debug_dropped_words_summary, uiState.droppedWords.size)
            val fullSummary = stringResource(
                if (showDroppedWords) R.string.debug_dropped_words_tap_hide else R.string.debug_dropped_words_tap_view,
                baseSummary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { showDroppedWords = !showDroppedWords },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = fullSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showDroppedWords) PandaIcons.ExpandLess else PandaIcons.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                AnimatedVisibility(
                    visible = showDroppedWords,
                    enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180)) + expandVertically(tween(220)),
                    exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140)) + shrinkVertically(tween(160))
                ) {
                    Text(
                        text = uiState.droppedWords.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun TeachModeSubScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()
    var macroNameInput by remember { mutableStateOf("") }
    var triggerPhraseInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SubScreenTopBar(
            title = stringResource(R.string.teach_title),
            onBack = onBack,
            trailingBadge = stringResource(R.string.teach_local_macros_badge)
        )

        // Intro & Primary Record Control
        EmberCard {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = PandaIcons.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.teach_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.teach_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!uiState.isTeaching) {
                    Button(
                        onClick = { viewModel.startTeaching() },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.teach_start))
                    }
                } else {
                    Button(
                        onClick = { viewModel.stopTeaching() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PandaTheme.semantic.successContainer,
                            contentColor = PandaTheme.semantic.onSuccessContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.teach_stop))
                    }
                    OutlinedButton(
                        onClick = { viewModel.cancelTeaching() },
                        modifier = Modifier
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(text = stringResource(R.string.teach_cancel))
                    }
                }
            }
        }

        // Recorded steps editor (when steps have been recorded)
        if (uiState.recordedSteps.isNotEmpty() && !uiState.isTeaching) {
            EmberCard {
                Text(
                    text = stringResource(R.string.teach_steps_count, uiState.recordedSteps.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.recordedSteps.forEachIndexed { index, step ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}. [${step.actionType}] ${step.text ?: step.contentDescription ?: step.viewId ?: step.className}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${step.packageName} • (${step.boundsLeft}, ${step.boundsTop})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val moveUpCd = stringResource(R.string.teach_cd_move_up)
                                    val moveDownCd = stringResource(R.string.teach_cd_move_down)
                                    val deleteStepCd = stringResource(R.string.teach_cd_delete_step)
                                    IconButton(
                                        onClick = { viewModel.moveRecordedStepUp(index) },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .semantics { contentDescription = moveUpCd }
                                    ) {
                                        Icon(
                                            imageVector = PandaIcons.ArrowUp,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveRecordedStepDown(index) },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .semantics { contentDescription = moveDownCd }
                                    ) {
                                        Icon(
                                            imageVector = PandaIcons.ArrowDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteRecordedStep(index) },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .semantics { contentDescription = deleteStepCd }
                                    ) {
                                        Icon(
                                            imageVector = PandaIcons.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = macroNameInput,
                    onValueChange = { macroNameInput = it },
                    label = { Text(stringResource(R.string.teach_prompt_name)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerPhraseInput,
                    onValueChange = { triggerPhraseInput = it },
                    label = { Text(stringResource(R.string.teach_prompt_trigger)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (triggerPhraseInput.isNotBlank()) {
                            viewModel.saveMacro(macroNameInput, triggerPhraseInput)
                            macroNameInput = ""
                            triggerPhraseInput = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(text = stringResource(R.string.teach_save))
                }
            }
        }

        // How Teach Mode Works (3 concise steps)
        EmberCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                text = stringResource(R.string.teach_how_it_works),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NumberedStepRow(number = 1, text = stringResource(R.string.teach_step_1), highlight = false)
            NumberedStepRow(number = 2, text = stringResource(R.string.teach_step_2), highlight = false)
            NumberedStepRow(number = 3, text = stringResource(R.string.teach_step_3), highlight = false)
        }

        // Saved Voice Macros
        if (uiState.userMacros.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.teach_saved_macros_title, uiState.userMacros.size),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )

                for (macro in uiState.userMacros) {
                    EmberCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = macro.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        R.string.teach_macro_trigger_steps,
                                        macro.triggerPhrase,
                                        macro.steps.size
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                val replayCd = stringResource(R.string.teach_cd_replay_macro, macro.name)
                                val deleteCd = stringResource(R.string.teach_cd_delete_macro, macro.name)
                                IconButton(
                                    onClick = { viewModel.replayMacro(macro) },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .semantics { contentDescription = replayCd }
                                ) {
                                    Icon(
                                        imageVector = PandaIcons.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteSavedMacro(macro.id) },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics { contentDescription = deleteCd }
                                ) {
                                    Icon(
                                        imageVector = PandaIcons.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessibilitySetupSubScreen(
    uiState: MainUiState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SubScreenTopBar(
            title = stringResource(R.string.accessibility_setup_title),
            onBack = onBack
        )

        // Why Accessibility Permission Is Needed
        EmberCard {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (uiState.isAccessibilityEnabled) {
                                PandaTheme.semantic.successContainer
                            } else {
                                PandaTheme.semantic.warningContainer
                            }
                        )
                ) {
                    Icon(
                        imageVector = PandaIcons.Accessibility,
                        contentDescription = null,
                        tint = if (uiState.isAccessibilityEnabled) {
                            PandaTheme.semantic.onSuccessContainer
                        } else {
                            PandaTheme.semantic.onWarningContainer
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.onboarding_accessibility_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            if (uiState.isAccessibilityEnabled) {
                                R.string.accessibility_status_enabled
                            } else {
                                R.string.accessibility_status_disabled
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isAccessibilityEnabled) {
                            PandaTheme.semantic.onSuccessContainer
                        } else {
                            PandaTheme.semantic.onWarningContainer
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.onboarding_accessibility_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // HyperOS Restricted Setting Guide
        EmberCard {
            Text(
                text = stringResource(R.string.onboarding_hyperos_restricted_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.onboarding_hyperos_restricted_steps),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(text = stringResource(R.string.open_accessibility_settings))
            }
        }

        // HyperOS Background Optimization
        HyperOsBackgroundCard(context = context)
    }
}

@Composable
private fun HyperOsBackgroundCard(context: Context) {
    EmberCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(
            text = stringResource(R.string.onboarding_hyperos_bg_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.onboarding_hyperos_bg_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { openHyperOsAutostart(context) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.btn_open_autostart),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center
                )
            }
            OutlinedButton(
                onClick = { openHyperOsBatterySaver(context) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.btn_open_battery_saver),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
        Text(
            text = stringResource(R.string.onboarding_recents_lock_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.onboarding_recents_lock_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    trailingBadge: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val backCd = stringResource(R.string.cd_back)
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics { contentDescription = backCd }
            ) {
                Icon(
                    imageVector = PandaIcons.ArrowBack,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
        }
        if (trailingBadge != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun EmberCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ActionRowCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: (() -> Unit)? = null
) {
    val modifier = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun NumberedStepRow(
    number: Int,
    text: String,
    highlight: Boolean
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    if (highlight) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                )
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun emberChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun buildVoiceSetupSummary(uiState: MainUiState): String {
    val langLabel = when (uiState.selectedLanguage) {
        "te-tenglish" -> stringResource(R.string.lang_te)
        "hi" -> stringResource(R.string.lang_hi)
        else -> stringResource(R.string.lang_en)
    }
    val modelShort = uiState.currentModel
    val wakeLabel = if (uiState.isWakeWordEnabled) {
        stringResource(R.string.wake_word_status_active)
    } else {
        stringResource(R.string.wake_word_status_inactive)
    }
    return "$langLabel • $modelShort • $wakeLabel"
}

private fun openHyperOsPopupSettings(context: Context) {
    try {
        val intent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            putExtra("extra_pkgname", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private fun openHyperOsAutostart(context: Context) {
    try {
        val intent = Intent().apply {
            component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private fun openHyperOsBatterySaver(context: Context) {
    try {
        val intent = Intent().apply {
            component = ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )
            putExtra("package_name", context.packageName)
            putExtra("package_label", context.getString(R.string.app_name))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
