package com.jaswanth.panda.classifier

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.ln
import kotlin.math.sqrt

data class IntentResult(
    val commandId: String,
    val confidence: Float,
    val matchedSlots: Map<String, String> = emptyMap(),
    val detectedLanguage: String = "en"
) {
    val intentId: String get() = commandId
}

typealias ClassificationResult = IntentResult

class IntentClassifier(private val context: Context? = null) {

    private val vocabulary = mutableMapOf<String, Int>()
    private val idf = mutableMapOf<String, Double>()
    private val classCentroids = mutableMapOf<String, FloatArray>()
    private var isTrained = false

    companion object {
        private const val MODEL_FILE = "intent_classifier_model.json"
        private const val NGRAM_MIN = 2
        private const val NGRAM_MAX = 3
    }

    init {
        context?.let { loadModel() }
    }

    /**
     * Extracts word tokens and character n-grams (2 to 3-grams) from preprocessed text.
     */
    fun extractFeatures(text: String): List<String> {
        val clean = PandaPreprocessor.preprocess(text)
        if (clean.isBlank()) return emptyList()

        val features = mutableListOf<String>()
        val words = clean.split("\\s+".toRegex()).filter { it.isNotBlank() }

        // Word tokens
        for (w in words) {
            features.add("W:$w")
        }

        // Phonetic word tokens
        val phonetic = PandaPreprocessor.getPhoneticKey(clean)
        for (p in phonetic.split("\\s+".toRegex()).filter { it.isNotBlank() }) {
            features.add("P:$p")
        }

        // Character n-grams across padded text
        val padded = "#$clean#"
        for (n in NGRAM_MIN..NGRAM_MAX) {
            if (padded.length >= n) {
                for (i in 0..padded.length - n) {
                    features.add("C:" + padded.substring(i, i + n))
                }
            }
        }

        return features
    }

    /**
     * Retrains on-device from labeled phrase pairs in under 2 seconds.
     * @param trainingData Map of intentId to list of training phrases
     */
    fun train(trainingData: Map<String, List<String>>) {
        trainWithTaught(trainingData, emptyMap())
    }

    /**
     * Retrains on-device with optional taught phrases weighted slightly lower (0.85)
     * than pack phrases (1.0) so fixed commands stay stable.
     */
    fun trainWithTaught(
        packData: Map<String, List<String>>,
        taughtData: Map<String, List<String>> = emptyMap()
    ) {
        val startTime = System.currentTimeMillis()

        vocabulary.clear()
        idf.clear()
        classCentroids.clear()

        val allDocsFeatures = mutableListOf<Triple<String, Map<String, Double>, Double>>() // (intent, tfMap, weight)
        val docFrequency = mutableMapOf<String, Int>()

        // 1. Process pack phrases (weight 1.0)
        for ((intent, phrases) in packData) {
            for (phrase in phrases) {
                val feats = extractFeatures(phrase)
                val tfMap = mutableMapOf<String, Double>()
                for (f in feats) {
                    tfMap[f] = (tfMap[f] ?: 0.0) + 1.0
                }
                for (f in tfMap.keys) {
                    docFrequency[f] = (docFrequency[f] ?: 0) + 1
                    if (!vocabulary.containsKey(f)) {
                        vocabulary[f] = vocabulary.size
                    }
                }
                allDocsFeatures.add(Triple(intent, tfMap, 1.0))
            }
        }

        // 2. Process taught phrases (weight 0.85)
        for ((intent, phrases) in taughtData) {
            for (phrase in phrases) {
                val feats = extractFeatures(phrase)
                val tfMap = mutableMapOf<String, Double>()
                for (f in feats) {
                    tfMap[f] = (tfMap[f] ?: 0.0) + 1.0
                }
                for (f in tfMap.keys) {
                    docFrequency[f] = (docFrequency[f] ?: 0) + 1
                    if (!vocabulary.containsKey(f)) {
                        vocabulary[f] = vocabulary.size
                    }
                }
                allDocsFeatures.add(Triple(intent, tfMap, 0.85))
            }
        }

        val totalDocs = allDocsFeatures.size
        if (totalDocs == 0) return

        // 3. Compute IDF: ln((1 + totalDocs) / (1 + df)) + 1
        for ((feat, df) in docFrequency) {
            idf[feat] = ln((1.0 + totalDocs) / (1.0 + df)) + 1.0
        }

        // 4. Compute weighted class centroids
        val vocabSize = vocabulary.size
        val classSums = mutableMapOf<String, FloatArray>()
        val classWeightSums = mutableMapOf<String, Double>()

        for ((intent, tfMap, weight) in allDocsFeatures) {
            val vec = FloatArray(vocabSize)
            var normSq = 0.0
            for ((feat, count) in tfMap) {
                val idx = vocabulary[feat] ?: continue
                val featIdf = idf[feat] ?: 1.0
                val tfIdf = (count * featIdf).toFloat()
                vec[idx] = tfIdf
                normSq += tfIdf * tfIdf
            }

            // L2 normalize document vector
            val norm = sqrt(normSq).toFloat()
            if (norm > 0f) {
                for (i in 0 until vocabSize) {
                    vec[i] /= norm
                }
            }

            val currentSum = classSums.getOrPut(intent) { FloatArray(vocabSize) }
            for (i in 0 until vocabSize) {
                currentSum[i] += (vec[i] * weight).toFloat()
            }
            classWeightSums[intent] = (classWeightSums[intent] ?: 0.0) + weight
        }

        // Normalize centroids
        for ((intent, sumVec) in classSums) {
            val totalWeight = classWeightSums[intent] ?: 1.0
            var centroidNormSq = 0.0
            for (i in 0 until vocabSize) {
                sumVec[i] /= totalWeight.toFloat()
                centroidNormSq += sumVec[i] * sumVec[i]
            }
            val norm = sqrt(centroidNormSq).toFloat()
            if (norm > 0f) {
                for (i in 0 until vocabSize) {
                    sumVec[i] /= norm
                }
            }
            classCentroids[intent] = sumVec
        }

        isTrained = true
        val durationMs = System.currentTimeMillis() - startTime
        try {
            android.util.Log.d("PandaClassifier", "Trained on $totalDocs samples in ${durationMs}ms with vocab=${vocabulary.size}")
        } catch (_: Throwable) {}

        context?.let { saveModel() }
    }

    /**
     * Required Stage 3 Interface:
     * fun classify(input: String): IntentResult
     */
    fun classify(input: String): IntentResult {
        if (!isTrained || classCentroids.isEmpty()) {
            return IntentResult("unknown", 0f, emptyMap(), PandaPreprocessor.detectLanguage(input))
        }

        val feats = extractFeatures(input)
        if (feats.isEmpty()) {
            return IntentResult("unknown", 0f, emptyMap(), PandaPreprocessor.detectLanguage(input))
        }

        val vocabSize = vocabulary.size
        val vec = FloatArray(vocabSize)
        var normSq = 0.0

        for (feat in feats) {
            val idx = vocabulary[feat] ?: continue
            val featIdf = idf[feat] ?: continue
            vec[idx] += featIdf.toFloat()
        }

        for (v in vec) {
            normSq += v * v
        }
        val norm = sqrt(normSq).toFloat()
        if (norm <= 0f) {
            return IntentResult("unknown", 0f, emptyMap(), PandaPreprocessor.detectLanguage(input))
        }

        for (i in 0 until vocabSize) {
            vec[i] /= norm
        }

        // Cosine similarity against each centroid
        var bestIntent = "unknown"
        var bestScore = -1.0

        for ((intent, centroid) in classCentroids) {
            var dot = 0.0
            for (i in 0 until vocabSize) {
                dot += vec[i] * centroid[i]
            }
            if (dot > bestScore) {
                bestScore = dot
                bestIntent = intent
            }
        }

        val confidence = bestScore.coerceIn(0.0, 1.0).toFloat()
        val detectedLanguage = PandaPreprocessor.detectLanguage(input)
        val slots = PandaPreprocessor.extractSlots(bestIntent, input)

        return IntentResult(
            commandId = bestIntent,
            confidence = confidence,
            matchedSlots = slots,
            detectedLanguage = detectedLanguage
        )
    }

    private fun saveModel() {
        val ctx = context ?: return
        try {
            val file = File(ctx.filesDir, MODEL_FILE)
            val json = JSONObject()

            val vocabObj = JSONObject()
            vocabulary.forEach { (k, v) -> vocabObj.put(k, v) }
            json.put("vocabulary", vocabObj)

            val idfObj = JSONObject()
            idf.forEach { (k, v) -> idfObj.put(k, v) }
            json.put("idf", idfObj)

            val centroidsObj = JSONObject()
            classCentroids.forEach { (intent, vec) ->
                val arr = JSONArray()
                vec.forEach { arr.put(it.toDouble()) }
                centroidsObj.put(intent, arr)
            }
            json.put("centroids", centroidsObj)

            file.writeText(json.toString(), Charsets.UTF_8)
        } catch (_: Exception) {}
    }

    private fun loadModel() {
        val ctx = context ?: return
        val file = File(ctx.filesDir, MODEL_FILE)
        if (!file.exists()) return

        try {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            vocabulary.clear()
            val vocabObj = json.getJSONObject("vocabulary")
            for (key in vocabObj.keys()) {
                vocabulary[key] = vocabObj.getInt(key)
            }

            idf.clear()
            val idfObj = json.getJSONObject("idf")
            for (key in idfObj.keys()) {
                idf[key] = idfObj.getDouble(key)
            }

            classCentroids.clear()
            val centroidsObj = json.getJSONObject("centroids")
            for (intent in centroidsObj.keys()) {
                val arr = centroidsObj.getJSONArray(intent)
                val vec = FloatArray(arr.length())
                for (i in 0 until arr.length()) {
                    vec[i] = arr.getDouble(i).toFloat()
                }
                classCentroids[intent] = vec
            }
            isTrained = true
        } catch (_: Exception) {}
    }
}
