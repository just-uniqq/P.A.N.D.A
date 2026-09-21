package com.jaswanth.panda

import com.jaswanth.panda.accessibility.RecipeLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeLoaderTest {

    private val sampleHyperOsJson = """
    {
      "version": 1,
      "oem": "hyperos",
      "recipes": {
        "clear_cache": {
          "package_name": "com.miui.securitycenter",
          "timeout_ms": 20000,
          "steps": [
            {
              "step_name": "open_storage",
              "action": "CLICK",
              "target_labels": ["Storage"],
              "target_view_ids": ["android:id/title"],
              "timeout_ms": 6000,
              "wait_after_ms": 1000
            },
            {
              "step_name": "click_clear_data_menu",
              "action": "CLICK",
              "target_labels": ["Clear data"],
              "target_view_ids": ["com.miui.securitycenter:id/action_menu_item_child_text"],
              "is_menu_trigger": true,
              "timeout_ms": 6000,
              "wait_after_ms": 1000
            },
            {
              "step_name": "select_clear_cache",
              "action": "CLICK",
              "target_labels": ["Clear cache"],
              "target_view_ids": ["android:id/text1"],
              "timeout_ms": 6000,
              "wait_after_ms": 1000
            },
            {
              "step_name": "confirm_clear_cache",
              "action": "CLICK",
              "target_labels": ["OK", "Confirm"],
              "target_view_ids": ["android:id/button1"],
              "timeout_ms": 6000,
              "wait_after_ms": 800
            }
          ]
        }
      }
    }
    """.trimIndent()

    @Test
    fun testParseRecipe() {
        val recipe = RecipeLoader.parseRecipe(sampleHyperOsJson, "clear_cache")
        assertNotNull(recipe)
        assertEquals("clear_cache", recipe!!.id)
        assertEquals("com.miui.securitycenter", recipe.packageName)
        assertEquals(4, recipe.steps.size)

        val step1 = recipe.steps[0]
        assertEquals("open_storage", step1.stepName)
        assertEquals("Storage", step1.targetLabels[0])
        assertEquals("android:id/title", step1.targetViewIds[0])

        val step2 = recipe.steps[1]
        assertTrue(step2.isMenuTrigger)
        assertEquals("Clear data", step2.targetLabels[0])

        val step3 = recipe.steps[2]
        assertEquals("Clear cache", step3.targetLabels[0])

        val step4 = recipe.steps[3]
        assertEquals("OK", step4.targetLabels[0])
    }
}
