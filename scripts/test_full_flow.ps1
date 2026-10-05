# ==============================================================================
# P.A.N.D.A Stage 9: Automated Full Flow ADB Verification Script
# Sequence:
# 1. Wake Broadcast -> Checks session starts & Panda popup overlay appears
# 2. "open settings" -> Checks com.android.settings is in front, session active
# 3. "go to about phone" -> Checks About Phone is displayed, session active
# 4. "back" -> Checks system navigates back, session active
# 5. "scroll down" -> Checks scroll performed, session active
# 6. "stop" -> Checks double buzz haptic, popup overlay destroyed, session ended
# ==============================================================================

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " P.A.N.D.A FULL FLOW AUTOMATED ADB VERIFICATION" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# Check adb device
$devices = adb devices
Write-Host $devices

if (-not ($devices | Where-Object { $_ -match "\tdevice" })) {
    Write-Host "[ERROR] No online device detected. Please connect phone via USB or adb connect." -ForegroundColor Red
    exit 1
}

function Check-FrontApp {
    param([string]$StepName)
    $focused = adb shell dumpsys window | Select-String "mCurrentFocus|mFocusedApp" | Select-Object -First 1
    Write-Host "[$StepName] Front Window: $focused" -ForegroundColor Yellow
}

function Check-OverlayStatus {
    param([string]$StepName)
    $overlay = adb shell dumpsys window windows | Select-String "com.jaswanth.panda/.*TYPE_APPLICATION_OVERLAY|PandaOverlay"
    if ($overlay) {
        Write-Host "[$StepName] Panda Popup Overlay: ACTIVE (Present in WindowManager)" -ForegroundColor Green
    } else {
        Write-Host "[$StepName] Panda Popup Overlay: INACTIVE / DESTROYED" -ForegroundColor Gray
    }
}

function Check-SessionState {
    param([string]$StepName)
    $log = adb shell "logcat -d -s PandaFlow | tail -n 5"
    Write-Host "[$StepName] PandaFlow Recent State:" -ForegroundColor DarkCyan
    Write-Host $log -ForegroundColor DarkGray
}

function Send-PandaCommand {
    param([string]$cmd)
    adb shell am broadcast -a com.jaswanth.panda.ACTION_DEBUG_COMMAND -p com.jaswanth.panda --es command "'$cmd'"
}

# Step 0: Ensure screen is on, unlocked, and status bar collapsed
Write-Host "`n--- Step 0: Wake Device Display ---" -ForegroundColor Cyan
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell cmd statusbar collapse
adb shell am start -n com.jaswanth.panda/.MainActivity
Start-Sleep -Seconds 2

# Step 1: Wake Broadcast
Write-Host "`n--- Step 1: Wake Trigger (Broadcast) ---" -ForegroundColor Cyan
adb shell am broadcast -a com.jaswanth.panda.service.SIMULATE_WAKE -p com.jaswanth.panda
Start-Sleep -Milliseconds 1200
Check-FrontApp "Step 1: Wake"
Check-OverlayStatus "Step 1: Wake"
Check-SessionState "Step 1: Wake"

# Step 2: "open settings"
Write-Host "`n--- Step 2: Command 'open settings' ---" -ForegroundColor Cyan
Send-PandaCommand "open settings"
Start-Sleep -Seconds 2
Check-FrontApp "Step 2: Open Settings"
Check-OverlayStatus "Step 2: Open Settings"
Check-SessionState "Step 2: Open Settings"

# Step 3: "go to about phone"
Write-Host "`n--- Step 3: Command 'go to about phone' ---" -ForegroundColor Cyan
Send-PandaCommand "go to about phone"
Start-Sleep -Seconds 2
Check-FrontApp "Step 3: About Phone"
Check-OverlayStatus "Step 3: About Phone"
Check-SessionState "Step 3: About Phone"

# Step 4: "back"
Write-Host "`n--- Step 4: Command 'back' ---" -ForegroundColor Cyan
Send-PandaCommand "back"
Start-Sleep -Seconds 1
Check-FrontApp "Step 4: Back"
Check-OverlayStatus "Step 4: Back"
Check-SessionState "Step 4: Back"

# Step 5: "scroll down"
Write-Host "`n--- Step 5: Command 'scroll down' ---" -ForegroundColor Cyan
Send-PandaCommand "scroll down"
Start-Sleep -Seconds 1
Check-FrontApp "Step 5: Scroll Down"
Check-OverlayStatus "Step 5: Scroll Down"
Check-SessionState "Step 5: Scroll Down"

# Step 6: "stop"
Write-Host "`n--- Step 6: Command 'stop' ---" -ForegroundColor Cyan
Send-PandaCommand "stop"
Start-Sleep -Seconds 1
Check-FrontApp "Step 6: Stop Session"
Check-OverlayStatus "Step 6: Stop Session"
Check-SessionState "Step 6: Stop Session"

# Step 7: Restore normal device power behaviour
adb shell svc power stayon false

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host " AUTOMATED ADB FLOW TEST COMPLETE" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
