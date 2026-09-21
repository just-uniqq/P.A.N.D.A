package com.jaswanth.panda.accessibility

class SafetyFilter {

    companion object {
        val FORBIDDEN_WORDS = listOf(
            "clear data",
            "clear all data",
            "uninstall",
            "force stop",
            "delete"
        )
    }

    /**
     * Checks if a target node text or description contains any dangerous action words.
     *
     * @param text Node text
     * @param contentDescription Node content description
     * @param isMenuTrigger Set to true only for the intermediate OEM menu button
     *                       (e.g., HyperOS uses "Clear data" as the title of the submenu containing "Clear cache").
     * @return true if the node is safe to tap, false if it violates safety rules.
     */
    fun isSafeToTap(
        text: CharSequence?,
        contentDescription: CharSequence?,
        isMenuTrigger: Boolean = false
    ): Boolean {
        val combined = "${text ?: ""} ${contentDescription ?: ""}".lowercase().trim()
        if (combined.isBlank()) return true

        // Strict deny-list check
        for (forbidden in FORBIDDEN_WORDS) {
            if (combined.contains(forbidden)) {
                // If it's explicitly designated as an OEM menu trigger, allow "clear data"
                // ONLY IF it does NOT contain the truly destructive terms ("clear all data", "delete", "uninstall", "force stop")
                if (isMenuTrigger && forbidden == "clear data") {
                    val hasDestructiveWords = combined.contains("clear all data") ||
                            combined.contains("delete") ||
                            combined.contains("uninstall") ||
                            combined.contains("force stop")
                    if (!hasDestructiveWords) {
                        continue
                    }
                }
                return false
            }
        }
        return true
    }

    /**
     * Requirement: Confirm tap ("OK") may ONLY run when the dialog title contains "Clear cache";
     * otherwise abort.
     */
    fun isConfirmationSafe(dialogTitle: CharSequence?): Boolean {
        if (dialogTitle.isNullOrBlank()) return false
        val clean = dialogTitle.toString().lowercase().trim()
        return clean.contains("clear cache")
    }
}
