package com.jaswanth.panda.command

import org.json.JSONObject

data class RegisteredSlot(
    val name: String,
    val type: String,
    val required: Boolean
)

data class RegisteredOperation(
    val operationId: String,
    val executionMode: String,
    val riskLevel: String,
    val requiresConfirmation: Boolean,
    val slots: List<RegisteredSlot>,
    val androidSupported: Boolean,
    val windowsSupported: Boolean
)

data class ParaphraseEntry(
    val operationId: String,
    val language: String,
    val script: String,
    val phrase: String,
    val arguments: Map<String, String>,
    val source: String,
    val reviewerStatus: String
)

data class AudioManifestEntry(
    val audioRef: String,
    val transcript: String,
    val language: String,
    val script: String,
    val speakerPseudonym: String,
    val speechVariety: String,
    val operationId: String,
    val arguments: Map<String, String>,
    val source: String,
    val license: String,
    val consentStatus: String,
    val split: String
)

object DataManifestValidator {

    fun loadRegistry(jsonContent: String): Map<String, RegisteredOperation> {
        val root = JSONObject(jsonContent)
        val opsArray = root.getJSONArray("operations")
        val map = linkedMapOf<String, RegisteredOperation>()

        for (i in 0 until opsArray.length()) {
            val obj = opsArray.getJSONObject(i)
            val id = obj.getString("operation_id")
            val slotsArr = obj.getJSONArray("slots")
            val slots = mutableListOf<RegisteredSlot>()
            for (j in 0 until slotsArr.length()) {
                val s = slotsArr.getJSONObject(j)
                slots.add(
                    RegisteredSlot(
                        name = s.getString("name"),
                        type = s.getString("type"),
                        required = s.getBoolean("required")
                    )
                )
            }
            val platforms = obj.getJSONObject("platforms")
            val androidSupported = platforms.getJSONObject("android").getBoolean("supported")
            val windowsSupported = platforms.getJSONObject("windows").getBoolean("supported")

            map[id] = RegisteredOperation(
                operationId = id,
                executionMode = obj.getString("execution_mode"),
                riskLevel = obj.getString("risk_level"),
                requiresConfirmation = obj.getBoolean("requires_confirmation"),
                slots = slots,
                androidSupported = androidSupported,
                windowsSupported = windowsSupported
            )
        }
        return map
    }

    fun validateParaphrases(
        jsonContent: String,
        registry: Map<String, RegisteredOperation>
    ): List<String> {
        val errors = mutableListOf<String>()
        val root = JSONObject(jsonContent)
        val entries = root.getJSONArray("entries")
        for (i in 0 until entries.length()) {
            val e = entries.getJSONObject(i)
            val opId = e.optString("operation_id")
            if (!registry.containsKey(opId)) {
                errors.add("Paraphrase[$i] references unregistered operation_id '$opId'")
            }
            for (field in listOf("language", "script", "phrase", "source", "reviewer_status")) {
                if (e.optString(field).isBlank()) {
                    errors.add("Paraphrase[$i] missing or blank '$field'")
                }
            }
            if (!e.has("arguments")) {
                errors.add("Paraphrase[$i] missing 'arguments' object")
            }
        }
        return errors
    }

    fun validateAudioManifest(
        jsonContent: String,
        registry: Map<String, RegisteredOperation>
    ): List<String> {
        val errors = mutableListOf<String>()
        val root = JSONObject(jsonContent)
        val entries = root.getJSONArray("entries")
        val trainSpeakers = mutableSetOf<String>()
        val valSpeakers = mutableSetOf<String>()
        val testSpeakers = mutableSetOf<String>()
        val validSplits = setOf("train", "val", "test")

        for (i in 0 until entries.length()) {
            val e = entries.getJSONObject(i)
            val opId = e.optString("operation_id")
            if (!registry.containsKey(opId)) {
                errors.add("Audio[$i] references unregistered operation_id '$opId'")
            }
            val requiredStrings = listOf(
                "audio_ref", "transcript", "language", "script",
                "speaker_pseudonym", "speech_variety", "source",
                "license", "consent_status", "split"
            )
            for (field in requiredStrings) {
                if (e.optString(field).isBlank()) {
                    errors.add("Audio[$i] missing or blank '$field'")
                }
            }
            val split = e.optString("split")
            if (split !in validSplits) {
                errors.add("Audio[$i] invalid split '$split'")
            } else {
                val speaker = e.optString("speaker_pseudonym")
                when (split) {
                    "train" -> trainSpeakers.add(speaker)
                    "val" -> valSpeakers.add(speaker)
                    "test" -> testSpeakers.add(speaker)
                }
            }
        }

        if (trainSpeakers.intersect(testSpeakers).isNotEmpty()) {
            errors.add("Speaker leakage between train and test splits")
        }
        if (trainSpeakers.intersect(valSpeakers).isNotEmpty()) {
            errors.add("Speaker leakage between train and val splits")
        }
        if (valSpeakers.intersect(testSpeakers).isNotEmpty()) {
            errors.add("Speaker leakage between val and test splits")
        }
        return errors
    }
}
