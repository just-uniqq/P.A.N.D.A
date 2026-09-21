# HyperOS UI Notes (POCO X7 Pro / Android 16)

Recorded on POCO X7 Pro running Xiaomi HyperOS (Android 16) via `adb shell uiautomator dump`.
Target Package for Settings & App Management: `com.miui.securitycenter`

---

## 1. Screen Flow Overview

To clear an app's cache on HyperOS, the path from App Details Settings (`android.settings.APPLICATION_DETAILS_SETTINGS`) is:
1. **App Info Screen** -> Tap **Storage**
2. **Storage Screen** -> Tap bottom action **Clear data** (opens Action Sheet dialog)
3. **Action Sheet (Bottom Sheet)** -> Tap **Clear cache**
4. **Confirmation Dialog** -> Tap **OK**

---

## 2. Screen Details & Node Attributes

### Screen 1: App Info Screen
- **Package**: `com.miui.securitycenter`
- **Activity Title**: `App info` (`com.miui.securitycenter:id/action_bar_title_expand`)
- **Target Item**:
  - **Text**: `"Storage"`
  - **Resource ID**: `android:id/title`
  - **Class**: `android.widget.TextView`
  - **Parent View**: `android.view.ViewGroup` (`clickable="true"`)
- **Danger Elements Present**:
  - Bottom bar (`com.miui.securitycenter:id/split_action_bar`) contains:
    - `"Force stop"` (`com.miui.securitycenter:id/action_menu_item_child_text`)
    - `"Uninstall updates"` or `"Uninstall"` (`com.miui.securitycenter:id/action_menu_item_child_text`)
    - `"Disable"` (`com.miui.securitycenter:id/action_menu_item_child_text`)
    - `"Clear data"` (`com.miui.securitycenter:id/action_menu_item_child_text`)
  - *Safety Note*: The service must ignore bottom bar buttons here and strictly navigate into `"Storage"`.

### Screen 2: Storage Screen (`Storage-<AppName>`)
- **Package**: `com.miui.securitycenter`
- **Activity Title**: `Storage-<AppName>` (e.g. `Storage-Chrome`, `com.miui.securitycenter:id/action_bar_title_expand`)
- **Metrics Displayed**:
  - `Total` (`android:id/title`) -> Value (`com.miui.securitycenter:id/text_right`)
  - `App size` (`android:id/title`) -> Value (`com.miui.securitycenter:id/text_right`)
  - `User data` (`android:id/title`) -> Value (`com.miui.securitycenter:id/text_right`)
  - `Cache` (`android:id/title`) -> Value (`com.miui.securitycenter:id/text_right`, e.g. `1.33 GB`)
- **Action Button**:
  - Bottom container: `com.miui.securitycenter:id/split_action_bar`
  - Button `class="android.widget.Button"`, `content-desc="Clear data"`
  - Child TextView: `com.miui.securitycenter:id/action_menu_item_child_text` with `text="Clear data"`
  - *HyperOS Specifics*: HyperOS does not display a direct "Clear cache" button on the Storage screen. It has a single bottom action titled `"Clear data"`. Tapping this action opens the secondary Action Sheet.

### Screen 3: Action Sheet (Bottom Dialog)
- **Package**: `com.miui.securitycenter`
- **Root View**: `com.miui.securitycenter:id/action_sheet_root_view`
- **Header**: `com.miui.securitycenter:id/action_sheet_message` (`text="Clear data"`)
- **Options List**: `com.miui.securitycenter:id/action_sheet_list_view` (`android.widget.ListView`)
  - Item 0 (Dangerous!): `text="Manage space"` or `text="Clear all data"` (`resource-id="android:id/text1"`)
  - Item 1 (Target): `text="Clear cache"` (`resource-id="android:id/text1"`)
- **Cancel Button**: `com.miui.securitycenter:id/action_sheet_cancel_button` (`text="Cancel"`)
- *Safety Note*: The service must match `"Clear cache"` specifically and DENY any selection containing `"Clear all data"`, `"Manage space"`, `"Clear data"`, or `"Delete"`.

### Screen 4: Confirmation Dialog
- **Package**: `com.miui.securitycenter`
- **Root View**: `com.miui.securitycenter:id/dialog_root_view`
- **Alert Title**: `com.miui.securitycenter:id/alertTitle` (`text="Clear cache?"`)
- **Actions Panel**: `com.miui.securitycenter:id/buttonPanel`
  - Cancel Button: `android:id/button2` (`text="Cancel"`)
  - OK Button (Target): `android:id/button1` (`text="OK"`)
- *Verification*: After tapping `"OK"`, the confirmation dialog dismisses, and the Cache value on Screen 2 drops to `0 B` or minimal size (e.g., small non-zero cache created immediately).

---

## 3. Recipe Strategy for HyperOS

Because HyperOS routes cache clearing through a menu button titled `"Clear data"`, the recipe separates step types:
1. `CLICK_BY_LABEL`: Find node matching labels `["Storage"]`, resource ID `android:id/title`.
2. `CLICK_MENU_TRIGGER`: Click bottom action button `com.miui.securitycenter:id/split_action_bar` or `com.miui.securitycenter:id/action_menu_item_child_text` to reveal the dialog.
3. `CLICK_BY_LABEL`: Find list item strictly matching `["Clear cache"]`, resource ID `android:id/text1`. Deny-list strictly active.
4. `CLICK_BY_LABEL`: Find confirm button matching `["OK", "Confirm"]`, resource ID `android:id/button1`.
