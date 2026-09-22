package com.jaswanth.panda.accessibility

class SafetyFilter {

    companion object {
        val FORBIDDEN_WORDS = listOf(
            "clear data",
            "clear all data",
            "uninstall",
            "force stop",
            "delete",
            "factory reset",
            "erase",
            "format",
            "sign out",
            "pay",
            "send money",
            "buy"
        )

        val RISKY_WORDS = listOf(
            "reset",
            "restart",
            "shut down",
            "shutdown",
            "turn off phone",
            "call"
        )
    }

    /**
     * Checks if a target node text or description contains any dangerous action words.
     *
     * @param text Node text
     * @param contentDescription Node content description
     * @param isMenuTrigger Set to true only for intermediate OEM menu button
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
                if (isMenuTrigger && forbidden == "clear data") {
                    val hasDestructiveWords = combined.contains("clear all data") ||
                            combined.contains("delete") ||
                            combined.contains("uninstall") ||
                            combined.contains("force stop") ||
                            combined.contains("factory reset") ||
                            combined.contains("erase")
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
     * Checks if a target action requires explicit voice confirmation ("yes" within 5s).
     */
    fun isRiskyAction(text: CharSequence?, contentDescription: CharSequence?): Boolean {
        val combined = "${text ?: ""} ${contentDescription ?: ""}".lowercase().trim()
        if (combined.isBlank()) return false
        return RISKY_WORDS.any { combined.contains(it) }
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
