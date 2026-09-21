package com.jaswanth.panda.teach

import org.json.JSONArray
import org.json.JSONObject

data class MacroStep(
    val actionType: String,
    val packageName: String,
    val className: String,
    val viewId: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val boundsLeft: Int = 0,
    val boundsTop: Int = 0,
    val boundsRight: Int = 0,
    val boundsBottom: Int = 0,
    val inputText: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("actionType", actionType)
        put("packageName", packageName)
        put("className", className)
        put("viewId", viewId ?: "")
        put("text", text ?: "")
        put("contentDescription", contentDescription ?: "")
        put("boundsLeft", boundsLeft)
        put("boundsTop", boundsTop)
        put("boundsRight", boundsRight)
        put("boundsBottom", boundsBottom)
        put("inputText", inputText ?: "")
    }

    companion object {
        fun fromJson(json: JSONObject): MacroStep = MacroStep(
            actionType = json.getString("actionType"),
            packageName = json.getString("packageName"),
            className = json.getString("className"),
            viewId = json.optString("viewId").ifBlank { null },
            text = json.optString("text").ifBlank { null },
            contentDescription = json.optString("contentDescription").ifBlank { null },
            boundsLeft = json.optInt("boundsLeft", 0),
            boundsTop = json.optInt("boundsTop", 0),
            boundsRight = json.optInt("boundsRight", 0),
            boundsBottom = json.optInt("boundsBottom", 0),
            inputText = json.optString("inputText").ifBlank { null }
        )
    }
}

data class UserMacro(
    val id: String,
    val name: String,
    val triggerPhrase: String,
    val steps: List<MacroStep>
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("triggerPhrase", triggerPhrase)
        val stepsArr = JSONArray()
        steps.forEach { stepsArr.put(it.toJson()) }
        put("steps", stepsArr)
    }

    companion object {
        fun fromJson(json: JSONObject): UserMacro {
            val id = json.getString("id")
            val name = json.getString("name")
            val triggerPhrase = json.getString("triggerPhrase")
            val stepsArr = json.getJSONArray("steps")
            val steps = mutableListOf<MacroStep>()
            for (i in 0 until stepsArr.length()) {
                steps.add(MacroStep.fromJson(stepsArr.getJSONObject(i)))
            }
            return UserMacro(id, name, triggerPhrase, steps)
        }
    }
}
