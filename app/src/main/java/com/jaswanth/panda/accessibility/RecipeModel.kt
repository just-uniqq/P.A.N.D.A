package com.jaswanth.panda.accessibility

import android.content.Context
import org.json.JSONObject

data class RecipeStep(
    val stepName: String,
    val action: String, // "CLICK"
    val targetLabels: List<String>,
    val targetViewIds: List<String>,
    val isMenuTrigger: Boolean = false,
    val requiresDialogTitle: String? = null,
    val timeoutMs: Long = 5000,
    val waitAfterMs: Long = 800
)

data class UiRecipe(
    val id: String,
    val packageName: String,
    val timeoutMs: Long,
    val steps: List<RecipeStep>
)

object RecipeLoader {

    fun loadRecipe(context: Context, recipeId: String, oem: String = "hyperos"): UiRecipe? {
        return try {
            val fileName = "recipes/$oem.json"
            val jsonString = context.assets.open(fileName).bufferedReader().use { it.readText() }
            parseRecipe(jsonString, recipeId)
        } catch (_: Exception) {
            null
        }
    }

    fun parseRecipe(jsonContent: String, recipeId: String): UiRecipe? {
        return try {
            val root = JSONObject(jsonContent)
            val recipesObj = root.getJSONObject("recipes")
            if (!recipesObj.has(recipeId)) return null

            val recipeJson = recipesObj.getJSONObject(recipeId)
            val pkgName = recipeJson.getString("package_name")
            val totalTimeout = recipeJson.optLong("timeout_ms", 20000)
            val stepsArr = recipeJson.getJSONArray("steps")
            val steps = mutableListOf<RecipeStep>()

            for (i in 0 until stepsArr.length()) {
                val stepObj = stepsArr.getJSONObject(i)
                val stepName = stepObj.getString("step_name")
                val action = stepObj.optString("action", "CLICK")
                val isMenuTrigger = stepObj.optBoolean("is_menu_trigger", false)
                val requiresDialogTitle = if (stepObj.has("requires_dialog_title")) stepObj.getString("requires_dialog_title") else null
                val timeoutMs = stepObj.optLong("timeout_ms", 5000)
                val waitAfterMs = stepObj.optLong("wait_after_ms", 800)

                val labels = mutableListOf<String>()
                val labelsArr = stepObj.getJSONArray("target_labels")
                for (j in 0 until labelsArr.length()) {
                    labels.add(labelsArr.getString(j))
                }

                val viewIds = mutableListOf<String>()
                val viewIdsArr = stepObj.getJSONArray("target_view_ids")
                for (j in 0 until viewIdsArr.length()) {
                    viewIds.add(viewIdsArr.getString(j))
                }

                steps.add(
                    RecipeStep(
                        stepName = stepName,
                        action = action,
                        targetLabels = labels,
                        targetViewIds = viewIds,
                        isMenuTrigger = isMenuTrigger,
                        requiresDialogTitle = requiresDialogTitle,
                        timeoutMs = timeoutMs,
                        waitAfterMs = waitAfterMs
                    )
                )
            }

            UiRecipe(
                id = recipeId,
                packageName = pkgName,
                timeoutMs = totalTimeout,
                steps = steps
            )
        } catch (_: Exception) {
            null
        }
    }
}
