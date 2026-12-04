package com.jaswanth.panda.windows

import java.awt.BasicStroke
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Component
import java.awt.Cursor
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GridLayout
import java.awt.RenderingHints
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.geom.Ellipse2D
import javax.swing.BorderFactory
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JSplitPane
import javax.swing.JTextField
import javax.swing.SwingConstants
import javax.swing.SwingUtilities
import javax.swing.Timer

private object EmberPalette {
    val charcoalBase = Color(0x15, 0x12, 0x0F)
    val charcoalLow = Color(0x1B, 0x16, 0x12)
    val charcoalRaised = Color(0x21, 0x1B, 0x16)
    val charcoalHigh = Color(0x2C, 0x24, 0x1D)
    val outline = Color(0x38, 0x30, 0x29)
    val ivoryInk = Color(0xF7, 0xF1, 0xE9)
    val mutedInk = Color(0xB8, 0xAE, 0xA6)
    val emberOrange = Color(0xFF, 0x8A, 0x00)
    val emberSoft = Color(0xFF, 0xB4, 0x5E)
    val emberDarkText = Color(0x2F, 0x15, 0x00)
    val emberContainer = Color(0x4E, 0x26, 0x00)
    val successBg = Color(0x1B, 0x33, 0x22)
    val successInk = Color(0xA5, 0xD6, 0xB2)
    val warningBg = Color(0x3D, 0x24, 0x08)
    val warningInk = Color(0xFF, 0xDC, 0xC4)
    val errorBg = Color(0x54, 0x14, 0x14)
    val errorInk = Color(0xFF, 0xB4, 0xAB)
}

fun main(args: Array<String>) {
    val parser = WindowsCommandParser()
    val executor = WindowsCommandExecutor()

    if (args.contains("--cli")) {
        runCli(parser, executor)
        return
    }

    SwingUtilities.invokeLater {
        launchEmberDesktopWindow(parser, executor)
    }
}

private fun runCli(parser: WindowsCommandParser, executor: WindowsCommandExecutor) {
    println("P.A.N.D.A Windows (Offline CLI) — type a command or 'exit'")
    var language = "en"
    while (true) {
        print("[$language] > ")
        val line = readlnOrNull()?.trim() ?: break
        if (line.equals("exit", ignoreCase = true) || line.equals("quit", ignoreCase = true)) break
        if (line.startsWith("/lang ")) {
            language = line.removePrefix("/lang ").trim()
            println("Switched language pack to: $language")
            continue
        }
        val cmd = parser.parse(line, language)
        val result = executor.execute(cmd)
        println("[${cmd.commandId}] ${if (result.success) "OK" else "ERR"}: ${result.message}")
    }
}

private class PandaEmblemPanel : JPanel() {
    var active: Boolean = false
        set(value) {
            field = value
            repaint()
        }

    init {
        preferredSize = Dimension(34, 34)
        isOpaque = false
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val g2 = g.create() as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)

        val s = minOf(width, height) / 40f
        g2.color = EmberPalette.charcoalHigh
        g2.fill(Ellipse2D.Float(5f * s, 6f * s, 10f * s, 10f * s))
        g2.fill(Ellipse2D.Float(25f * s, 6f * s, 10f * s, 10f * s))
        g2.color = if (active) EmberPalette.emberOrange else Color(0x6E, 0x65, 0x5E)
        g2.stroke = BasicStroke(1.3f * s)
        g2.draw(Ellipse2D.Float(5f * s, 6f * s, 10f * s, 10f * s))
        g2.draw(Ellipse2D.Float(25f * s, 6f * s, 10f * s, 10f * s))

        g2.color = EmberPalette.ivoryInk
        g2.fill(Ellipse2D.Float(7f * s, 8f * s, 26f * s, 26f * s))

        g2.color = EmberPalette.charcoalRaised
        g2.fill(Ellipse2D.Float(11.3f * s, 15.7f * s, 6.4f * s, 7.6f * s))
        g2.fill(Ellipse2D.Float(22.3f * s, 15.7f * s, 6.4f * s, 7.6f * s))

        g2.color = if (active) EmberPalette.emberSoft else EmberPalette.ivoryInk
        g2.fill(Ellipse2D.Float(13.8f * s, 17.8f * s, 2.3f * s, 2.3f * s))
        g2.fill(Ellipse2D.Float(23.8f * s, 17.8f * s, 2.3f * s, 2.3f * s))

        g2.color = EmberPalette.charcoalRaised
        g2.fill(Ellipse2D.Float(17.8f * s, 22.5f * s, 4.4f * s, 3.0f * s))
        g2.dispose()
    }
}

private class JarvisOrbPanel(private val onOrbClick: () -> Unit) : JPanel() {
    var jarvisState: JarvisState = JarvisState.IDLE
        set(value) {
            field = value
            repaint()
        }

    var micLevel: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            repaint()
        }

    private var pulsePhase = 0f
    private val pulseTimer = Timer(40) {
        if (jarvisState == JarvisState.LISTENING || jarvisState == JarvisState.WAKE_LISTENING) {
            pulsePhase = (pulsePhase + 0.08f) % (Math.PI.toFloat() * 2f)
            repaint()
        }
    }

    init {
        preferredSize = Dimension(136, 136)
        minimumSize = Dimension(136, 136)
        isOpaque = false
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        toolTipText = "Start or stop hands-free listening"
        addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                onOrbClick()
            }
        })
        pulseTimer.start()
    }

    fun stopTimer() {
        pulseTimer.stop()
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        val g2 = g.create() as Graphics2D
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)

        val cx = width / 2f
        val cy = height / 2f
        val pulse = (Math.sin(pulsePhase.toDouble()).toFloat() + 1f) * 0.5f

        val isActive = jarvisState == JarvisState.LISTENING ||
            jarvisState == JarvisState.FINALIZING ||
            jarvisState == JarvisState.EXECUTING
        val isWake = jarvisState == JarvisState.WAKE_LISTENING

        if (isActive) {
            val haloR = 48f + (micLevel * 14f) + (pulse * 5f)
            g2.color = Color(0xFF, 0x8A, 0x00, 48)
            g2.fill(Ellipse2D.Float(cx - haloR, cy - haloR, haloR * 2f, haloR * 2f))

            val ringR = 44f + (micLevel * 8f)
            g2.color = EmberPalette.emberSoft
            g2.stroke = BasicStroke(2f)
            g2.draw(Ellipse2D.Float(cx - ringR, cy - ringR, ringR * 2f, ringR * 2f))
        } else if (isWake) {
            val wakeR = 45f + (micLevel * 8f) + (pulse * 2.5f)
            g2.color = Color(0xFF, 0xB4, 0x5E, 55)
            g2.stroke = BasicStroke(1.5f)
            g2.draw(Ellipse2D.Float(cx - wakeR, cy - wakeR, wakeR * 2f, wakeR * 2f))
        }

        val coreR = 38f
        g2.color = when (jarvisState) {
            JarvisState.LISTENING, JarvisState.FINALIZING, JarvisState.EXECUTING -> EmberPalette.emberOrange
            JarvisState.WAKE_LISTENING -> EmberPalette.charcoalHigh
            JarvisState.AWAITING_CONFIRMATION -> EmberPalette.warningBg
            JarvisState.ERROR -> EmberPalette.errorBg
            JarvisState.IDLE -> EmberPalette.charcoalRaised
        }
        g2.fill(Ellipse2D.Float(cx - coreR, cy - coreR, coreR * 2f, coreR * 2f))

        g2.color = when (jarvisState) {
            JarvisState.LISTENING, JarvisState.FINALIZING, JarvisState.EXECUTING -> EmberPalette.emberSoft
            JarvisState.AWAITING_CONFIRMATION -> EmberPalette.emberOrange
            JarvisState.ERROR -> EmberPalette.errorInk
            else -> EmberPalette.outline
        }
        g2.stroke = BasicStroke(2f)
        g2.draw(Ellipse2D.Float(cx - coreR, cy - coreR, coreR * 2f, coreR * 2f))

        val glyphColor = if (isActive) EmberPalette.emberDarkText else EmberPalette.ivoryInk
        g2.color = glyphColor
        g2.stroke = BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g2.fillRoundRect((cx - 5f).toInt(), (cy - 12f).toInt(), 10, 15, 10, 10)
        g2.drawArc((cx - 10f).toInt(), (cy - 9f).toInt(), 20, 15, 180, 180)
        g2.drawLine(cx.toInt(), (cy + 6f).toInt(), cx.toInt(), (cy + 12f).toInt())
        g2.drawLine((cx - 6f).toInt(), (cy + 12f).toInt(), (cx + 6f).toInt(), (cy + 12f).toInt())

        g2.dispose()
    }
}

private fun launchEmberDesktopWindow(parser: WindowsCommandParser, executor: WindowsCommandExecutor) {
    val frame = JFrame("P.A.N.D.A — Offline Windows Assistant").apply {
        defaultCloseOperation = JFrame.EXIT_ON_CLOSE
        minimumSize = Dimension(880, 580)
        preferredSize = Dimension(960, 640)
        layout = BorderLayout()
        contentPane.background = EmberPalette.charcoalBase
    }

    val pandaEmblem = PandaEmblemPanel()
    val stateTitleLabel = JLabel("Idle", SwingConstants.CENTER).apply {
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.BOLD, 18)
    }
    val stateDetailLabel = JLabel("Starting offline voice engine...", SwingConstants.CENTER).apply {
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.PLAIN, 13)
    }
    val liveTranscriptLabel = JLabel("<html><body style='width:380px'>No speech detected yet.</body></html>", SwingConstants.LEFT).apply {
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.BOLD, 16)
    }
    val diagnosticLabel = JLabel("<html><body style='width:380px'>Mic: 0% | Engine: starting...</body></html>", SwingConstants.LEFT).apply {
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.PLAIN, 11)
    }
    var diagMicPct = 0
    var diagEngine = "starting..."
    var diagDetail = "Waiting for audio"
    fun refreshDiagnosticLabel() {
        diagnosticLabel.text = "<html><body style='width:380px'>${escapeHtml("Mic: ${diagMicPct}% | $diagEngine | $diagDetail")}</body></html>"
    }
    val lastOpLabel = JLabel("READY", SwingConstants.LEFT).apply {
        foreground = EmberPalette.emberSoft
        font = Font("SansSerif", Font.BOLD, 12)
    }
    val lastResultLabel = JLabel("Start hands-free mode or say \"Hey Panda\".", SwingConstants.LEFT).apply {
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.PLAIN, 14)
    }

    val primarySessionButton = JButton("Start Hands-Free Session").apply {
        background = EmberPalette.emberOrange
        foreground = EmberPalette.emberDarkText
        font = Font("SansSerif", Font.BOLD, 14)
        isFocusPainted = false
        border = BorderFactory.createEmptyBorder(12, 22, 12, 22)
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
    }

    val confirmPanel = JPanel(FlowLayout(FlowLayout.LEFT, 8, 0)).apply {
        isOpaque = false
        isVisible = false
    }
    val confirmBtn = JButton("Confirm Action").apply {
        background = EmberPalette.emberOrange
        foreground = EmberPalette.emberDarkText
        font = Font("SansSerif", Font.BOLD, 12)
        isFocusPainted = false
    }
    val cancelBtn = JButton("Cancel").apply {
        background = EmberPalette.charcoalHigh
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.PLAIN, 12)
        isFocusPainted = false
    }
    confirmPanel.add(confirmBtn)
    confirmPanel.add(cancelBtn)

    val historyPanel = JPanel().apply {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
        background = EmberPalette.charcoalLow
        border = BorderFactory.createEmptyBorder(10, 12, 10, 12)
    }
    val historyScroll = JScrollPane(historyPanel).apply {
        border = BorderFactory.createLineBorder(EmberPalette.outline, 1)
        background = EmberPalette.charcoalLow
        viewport.background = EmberPalette.charcoalLow
        verticalScrollBar.unitIncrement = 16
    }

    lateinit var session: WindowsVoiceSession
    lateinit var orbPanel: JarvisOrbPanel

    fun appendHistoryItem(event: ConversationEvent) {
        val isUser = event.speaker.startsWith("You")
        val card = JPanel(BorderLayout(4, 2)).apply {
            background = if (isUser) EmberPalette.emberContainer else EmberPalette.charcoalRaised
            border = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(
                    if (isUser) EmberPalette.emberOrange else EmberPalette.outline,
                    1,
                    true
                ),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
            )
            maximumSize = Dimension(Int.MAX_VALUE, 84)
            alignmentX = Component.LEFT_ALIGNMENT
        }
        val header = JLabel(
            if (event.operationId != null) "${event.speaker} • ${event.operationId}" else event.speaker
        ).apply {
            foreground = if (isUser) EmberPalette.emberSoft else {
                if (event.isSuccess) EmberPalette.successInk else EmberPalette.errorInk
            }
            font = Font("SansSerif", Font.BOLD, 11)
        }
        val body = JLabel("<html><body style='width:280px'>${escapeHtml(event.text)}</body></html>").apply {
            foreground = EmberPalette.ivoryInk
            font = Font("SansSerif", Font.PLAIN, 13)
        }
        card.add(header, BorderLayout.NORTH)
        card.add(body, BorderLayout.CENTER)
        historyPanel.add(card)
        historyPanel.add(Box.createVerticalStrut(6))
        historyPanel.revalidate()
        SwingUtilities.invokeLater {
            val bar = historyScroll.verticalScrollBar
            bar.value = bar.maximum
        }
    }

    val toggleHandsFree = {
        when (session.currentState) {
            JarvisState.LISTENING, JarvisState.FINALIZING, JarvisState.EXECUTING -> session.stopHandsFreeSession()
            else -> session.startHandsFreeSession()
        }
    }

    orbPanel = JarvisOrbPanel { toggleHandsFree() }
    primarySessionButton.addActionListener { toggleHandsFree() }
    confirmBtn.addActionListener { session.confirmPendingAction() }
    cancelBtn.addActionListener { session.cancelPendingAction() }

    var updatingBackendBox = false
    val backendBox = JComboBox(SpeechBackendType.entries.map { it.label }.toTypedArray()).apply {
        background = EmberPalette.charcoalRaised
        foreground = EmberPalette.ivoryInk
        selectedIndex = 0 // Whisper (Offline) default
        addActionListener {
            if (!updatingBackendBox) {
                val chosen = SpeechBackendType.entries.getOrNull(selectedIndex) ?: SpeechBackendType.WHISPER
                session.switchSpeechBackend(chosen)
            }
        }
    }

    var updatingModelBox = false
    val modelBox = JComboBox(WhisperModelOption.entries.map { it.label }.toTypedArray()).apply {
        background = EmberPalette.charcoalRaised
        foreground = EmberPalette.ivoryInk
        selectedIndex = 0 // small (default)
        addActionListener {
            if (!updatingModelBox) {
                val chosen = WhisperModelOption.entries.getOrNull(selectedIndex) ?: WhisperModelOption.SMALL
                session.setWhisperModel(chosen)
            }
        }
    }

    val voiceListener = object : WindowsVoiceListener {
        override fun onStateChanged(state: JarvisState, statusText: String) {
            SwingUtilities.invokeLater {
                orbPanel.jarvisState = state
                pandaEmblem.active = state == JarvisState.LISTENING ||
                    state == JarvisState.FINALIZING ||
                    state == JarvisState.EXECUTING

                stateTitleLabel.text = when (state) {
                    JarvisState.IDLE -> "Idle"
                    JarvisState.WAKE_LISTENING -> "Standby (Wake Word)"
                    JarvisState.LISTENING -> "Listening (Hands-Free)"
                    JarvisState.FINALIZING -> "Finalizing..."
                    JarvisState.EXECUTING -> "Executing..."
                    JarvisState.AWAITING_CONFIRMATION -> "Confirmation Required"
                    JarvisState.ERROR -> "Microphone / ASR Error"
                }
                stateDetailLabel.text = statusText

                val inHandsFree = state == JarvisState.LISTENING ||
                    state == JarvisState.FINALIZING ||
                    state == JarvisState.EXECUTING
                primarySessionButton.text = if (inHandsFree) {
                    "Stop Hands-Free Session"
                } else {
                    "Start Hands-Free Session"
                }
                primarySessionButton.background = if (inHandsFree) EmberPalette.charcoalHigh else EmberPalette.emberOrange
                primarySessionButton.foreground = if (inHandsFree) EmberPalette.ivoryInk else EmberPalette.emberDarkText

                confirmPanel.isVisible = (state == JarvisState.AWAITING_CONFIRMATION)
            }
        }

        override fun onMicLevel(rms: Float) {
            SwingUtilities.invokeLater {
                orbPanel.micLevel = rms
                diagMicPct = (rms * 100f).toInt().coerceIn(0, 100)
                refreshDiagnosticLabel()
            }
        }

        override fun onDiagnostic(stage: String, detail: String) {
            SwingUtilities.invokeLater {
                when (stage) {
                    "CULTURE", "RECOGNIZERS", "GRAMMAR" -> diagEngine = "$stage: $detail"
                    else -> diagDetail = "$stage: $detail"
                }
                refreshDiagnosticLabel()
            }
        }

        override fun onPartialTranscript(text: String) {
            SwingUtilities.invokeLater {
                if (text.isBlank()) {
                    liveTranscriptLabel.foreground = EmberPalette.mutedInk
                    liveTranscriptLabel.text = "<html><body style='width:380px'>Listening for command...</body></html>"
                } else {
                    liveTranscriptLabel.foreground = EmberPalette.emberSoft
                    liveTranscriptLabel.text = "<html><body style='width:380px'>&ldquo;${escapeHtml(text)}&rdquo;</body></html>"
                }
            }
        }

        override fun onLastResultChanged(operationId: String, summary: String, isSuccess: Boolean) {
            SwingUtilities.invokeLater {
                lastOpLabel.text = operationId
                lastOpLabel.foreground = if (isSuccess) EmberPalette.successInk else EmberPalette.errorInk
                lastResultLabel.text = "<html><body style='width:380px'>${escapeHtml(summary)}</body></html>"
            }
        }

        override fun onConversationEvent(event: ConversationEvent) {
            SwingUtilities.invokeLater {
                if (event.speaker.startsWith("You")) {
                    liveTranscriptLabel.foreground = EmberPalette.ivoryInk
                    liveTranscriptLabel.text = "<html><body style='width:380px'>&ldquo;${escapeHtml(event.text)}&rdquo;</body></html>"
                }
                appendHistoryItem(event)
            }
        }

        override fun onBackendChanged(backend: SpeechBackendType) {
            SwingUtilities.invokeLater {
                updatingBackendBox = true
                try {
                    backendBox.selectedIndex = SpeechBackendType.entries.indexOf(backend).coerceAtLeast(0)
                } finally {
                    updatingBackendBox = false
                }
            }
        }

        override fun onWhisperModelChanged(model: WhisperModelOption) {
            SwingUtilities.invokeLater {
                updatingModelBox = true
                try {
                    modelBox.selectedIndex = WhisperModelOption.entries.indexOf(model).coerceAtLeast(0)
                } finally {
                    updatingModelBox = false
                }
            }
        }
    }

    session = WindowsVoiceSession(parser, executor, voiceListener)

    // Top Header Bar
    val headerBar = JPanel(BorderLayout()).apply {
        background = EmberPalette.charcoalBase
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, EmberPalette.outline),
            BorderFactory.createEmptyBorder(12, 20, 12, 20)
        )
    }
    val brandRow = JPanel(FlowLayout(FlowLayout.LEFT, 10, 0)).apply { isOpaque = false }
    brandRow.add(pandaEmblem)
    brandRow.add(JLabel("P.A.N.D.A. Desktop").apply {
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.BOLD, 19)
    })
    val offlineBadge = JLabel("  100% Offline  ").apply {
        isOpaque = true
        background = EmberPalette.successBg
        foreground = EmberPalette.successInk
        font = Font("SansSerif", Font.BOLD, 12)
        border = BorderFactory.createEmptyBorder(6, 10, 6, 10)
    }
    headerBar.add(brandRow, BorderLayout.WEST)
    headerBar.add(offlineBadge, BorderLayout.EAST)

    // LEFT PANE: Primary Hands-Free Control + Live Transcript + Last Result + Optional Manual Mode
    val leftPane = JPanel(BorderLayout(0, 14)).apply {
        background = EmberPalette.charcoalBase
        border = BorderFactory.createEmptyBorder(18, 20, 18, 14)
    }

    val heroCard = JPanel().apply {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
        background = EmberPalette.charcoalRaised
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EmberPalette.outline, 1, true),
            BorderFactory.createEmptyBorder(12, 18, 12, 18)
        )
    }
    orbPanel.alignmentX = Component.CENTER_ALIGNMENT
    stateTitleLabel.alignmentX = Component.CENTER_ALIGNMENT
    stateDetailLabel.alignmentX = Component.CENTER_ALIGNMENT
    primarySessionButton.alignmentX = Component.CENTER_ALIGNMENT

    heroCard.add(orbPanel)
    heroCard.add(Box.createVerticalStrut(8))
    heroCard.add(stateTitleLabel)
    heroCard.add(Box.createVerticalStrut(4))
    heroCard.add(stateDetailLabel)
    heroCard.add(Box.createVerticalStrut(14))
    heroCard.add(primarySessionButton)

    val statusCards = JPanel().apply {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
        isOpaque = false
    }

    val transcriptCard = JPanel(BorderLayout(0, 6)).apply {
        background = EmberPalette.charcoalRaised
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EmberPalette.outline, 1, true),
            BorderFactory.createEmptyBorder(10, 14, 10, 14)
        )
        preferredSize = Dimension(0, 110)
        minimumSize = Dimension(0, 96)
    }
    transcriptCard.add(JLabel("LIVE TRANSCRIPT").apply {
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.BOLD, 11)
    }, BorderLayout.NORTH)
    transcriptCard.add(liveTranscriptLabel, BorderLayout.CENTER)
    transcriptCard.add(diagnosticLabel, BorderLayout.SOUTH)

    val resultCard = JPanel(BorderLayout(0, 6)).apply {
        background = EmberPalette.charcoalRaised
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EmberPalette.outline, 1, true),
            BorderFactory.createEmptyBorder(12, 14, 12, 14)
        )
    }
    val resultHeader = JPanel(BorderLayout()).apply { isOpaque = false }
    resultHeader.add(JLabel("LAST EXECUTION").apply {
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.BOLD, 11)
    }, BorderLayout.WEST)
    resultHeader.add(lastOpLabel, BorderLayout.EAST)
    resultCard.add(resultHeader, BorderLayout.NORTH)
    resultCard.add(lastResultLabel, BorderLayout.CENTER)
    resultCard.add(confirmPanel, BorderLayout.SOUTH)

    statusCards.add(transcriptCard)
    statusCards.add(Box.createVerticalStrut(10))
    statusCards.add(resultCard)

    val centerLeft = JPanel(BorderLayout(0, 12)).apply {
        isOpaque = false
        add(heroCard, BorderLayout.NORTH)
        add(statusCards, BorderLayout.CENTER)
    }

    // Optional Manual Mode Footer (strictly separated from hands-free loop)
    val manualPanel = JPanel(BorderLayout(8, 4)).apply {
        isOpaque = false
    }
    manualPanel.add(JLabel("Optional manual mode (text):").apply {
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.PLAIN, 11)
    }, BorderLayout.NORTH)
    val commandField = JTextField().apply {
        background = EmberPalette.charcoalRaised
        foreground = EmberPalette.ivoryInk
        caretColor = EmberPalette.emberOrange
        font = Font("SansSerif", Font.PLAIN, 13)
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EmberPalette.outline, 1, true),
            BorderFactory.createEmptyBorder(8, 10, 8, 10)
        )
    }
    val sendButton = JButton("Send").apply {
        background = EmberPalette.charcoalHigh
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.BOLD, 12)
        isFocusPainted = false
    }
    val submitManual = {
        val text = commandField.text.trim()
        if (text.isNotEmpty()) {
            commandField.text = ""
            session.submitManualText(text)
        }
    }
    sendButton.addActionListener { submitManual() }
    commandField.addActionListener { submitManual() }

    val manualRow = JPanel(BorderLayout(8, 0)).apply { isOpaque = false }
    manualRow.add(commandField, BorderLayout.CENTER)
    manualRow.add(sendButton, BorderLayout.EAST)
    manualPanel.add(manualRow, BorderLayout.CENTER)

    leftPane.add(centerLeft, BorderLayout.CENTER)
    leftPane.add(manualPanel, BorderLayout.SOUTH)

    // RIGHT PANE: Recent History + Compact Secondary Settings
    val rightPane = JPanel(BorderLayout(0, 12)).apply {
        background = EmberPalette.charcoalBase
        border = BorderFactory.createEmptyBorder(18, 10, 18, 20)
    }

    val historyHeader = JPanel(BorderLayout()).apply { isOpaque = false }
    historyHeader.add(JLabel("RECENT COMMANDS & RESULTS").apply {
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.BOLD, 12)
    }, BorderLayout.WEST)
    val clearHistoryBtn = JButton("Clear").apply {
        background = EmberPalette.charcoalHigh
        foreground = EmberPalette.mutedInk
        font = Font("SansSerif", Font.PLAIN, 11)
        isFocusPainted = false
        addActionListener {
            historyPanel.removeAll()
            historyPanel.revalidate()
            historyPanel.repaint()
        }
    }
    historyHeader.add(clearHistoryBtn, BorderLayout.EAST)

    val settingsCard = JPanel(GridLayout(3, 1, 0, 6)).apply {
        background = EmberPalette.charcoalLow
        border = BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(EmberPalette.outline, 1, true),
            BorderFactory.createEmptyBorder(10, 12, 10, 12)
        )
    }
    val settingsRow1 = JPanel(FlowLayout(FlowLayout.LEFT, 10, 0)).apply { isOpaque = false }
    val langBox = JComboBox(arrayOf("en", "hi_hinglish", "te_tenglish")).apply {
        background = EmberPalette.charcoalRaised
        foreground = EmberPalette.ivoryInk
        addActionListener {
            session.currentLanguage = selectedItem as? String ?: "en"
        }
    }
    val ttsToggle = JCheckBox("Voice replies", true).apply {
        isOpaque = false
        foreground = EmberPalette.mutedInk
        addActionListener {
            session.voiceRepliesEnabled = isSelected
        }
    }
    settingsRow1.add(JLabel("Pack:").apply { foreground = EmberPalette.mutedInk })
    settingsRow1.add(langBox)
    settingsRow1.add(ttsToggle)

    val settingsRow2 = JPanel(FlowLayout(FlowLayout.LEFT, 10, 0)).apply { isOpaque = false }
    val standbyBtn = JButton("Wake-Word Standby").apply {
        background = EmberPalette.charcoalHigh
        foreground = EmberPalette.ivoryInk
        font = Font("SansSerif", Font.PLAIN, 12)
        isFocusPainted = false
        addActionListener { session.startWakeStandby() }
    }
    settingsRow2.add(JLabel("ASR:").apply { foreground = EmberPalette.mutedInk })
    settingsRow2.add(backendBox)
    settingsRow2.add(JLabel("Model:").apply { foreground = EmberPalette.mutedInk })
    settingsRow2.add(modelBox)
    settingsRow2.add(standbyBtn)

    val settingsRow3 = JPanel(FlowLayout(FlowLayout.LEFT, 10, 0)).apply { isOpaque = false }
    val keepClipsToggle = JCheckBox("Save last 5 clips (stores audio on disk)", false).apply {
        isOpaque = false
        foreground = EmberPalette.mutedInk
        toolTipText = "Stores last 5 WAV clips in logs/clips/ on disk while checked"
        addActionListener {
            session.setKeepLastClips(isSelected)
        }
    }
    settingsRow3.add(keepClipsToggle)

    settingsCard.add(settingsRow1)
    settingsCard.add(settingsRow2)
    settingsCard.add(settingsRow3)

    rightPane.add(historyHeader, BorderLayout.NORTH)
    rightPane.add(historyScroll, BorderLayout.CENTER)
    rightPane.add(settingsCard, BorderLayout.SOUTH)

    val splitPane = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPane, rightPane).apply {
        resizeWeight = 0.56
        dividerSize = 4
        border = null
        background = EmberPalette.charcoalBase
    }

    frame.add(headerBar, BorderLayout.NORTH)
    frame.add(splitPane, BorderLayout.CENTER)

    frame.addWindowListener(object : WindowAdapter() {
        override fun windowClosing(e: WindowEvent?) {
            orbPanel.stopTimer()
            session.shutdown()
        }
    })

    appendHistoryItem(
        ConversationEvent(
            "P.A.N.D.A",
            "Click 'Start Hands-Free Session' or say \"Hey Panda\", \"Oye Panda\", or \"Panda\".",
            null,
            true
        )
    )

    frame.pack()
    frame.setLocationRelativeTo(null)
    frame.isVisible = true
    session.startAsync("whisper")
}

private fun escapeHtml(text: String): String {
    return text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
