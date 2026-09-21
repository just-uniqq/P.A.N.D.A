package com.jaswanth.panda.classifier

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.ln
import kotlin.math.sqrt

data class ClassificationResult(
    val intentId: String,
    val confidence: Double
)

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
     * Extracts word tokens and character n-grams (2 to 3-grams) from text.
     */
    fun extractFeatures(text: String): List<String> {
        val clean = text.lowercase().trim()
        if (clean.isBlank()) return emptyList()

        val features = mutableListOf<String>()
        val words = clean.split("\\s+".toRegex()).filter { it.isNotBlank() }

        // Unigrams (words)
        for (w in words) {
            features.add("W:$w")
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
        val startTime = System.currentTimeMillis()

        vocabulary.clear()
        idf.clear()
        classCentroids.clear()

        // 1. Build document frequency across all training instances
        val docCount = trainingData.values.sumOf { it.size }
        if (docCount == 0) return

        val docFrequency = mutableMapOf<String, Int>()
        val allDocsFeatures = mutableListOf<Pair<String, Map<String, Double>>>()

        for ((intent, phrases) in trainingData) {
            for (phrase in phrases) {
                val feats = extractFeatures(phrase)
                val tfMap = mutableMapOf<String, Double>()
                for (f in feats) {
                    tfMap[f] = (tfMap[f] ?: 0.0) + 1.0
                }
                // Update DF
                for (f in tfMap.keys) {
                    docFrequency[f] = (docFrequency[f] ?: 0) + 1
                    if (!vocabulary.containsKey(f)) {
                        vocabulary[f] = vocabulary.size
                    }
                }
                allDocsFeatures.add(Pair(intent, tfMap))
            }
        }

        // 2. Compute IDF: ln((1 + docCount) / (1 + df)) + 1
        for ((feat, df) in docFrequency) {
            idf[feat] = ln((1.0 + docCount) / (1.0 + df)) + 1.0
        }

        // 3. Compute class centroids
        val classSums = mutableMapOf<String, FloatArray>()
        val classCounts = mutableMapOf<String, Int>()
        val vocabSize = vocabulary.size

        for ((intent, tfMap) in allDocsFeatures) {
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
                currentSum[i] += vec[i]
            }
            classCounts[intent] = (classCounts[intent] ?: 0) + 1
        }

        // Normalize centroids
        for ((intent, sumVec) in classSums) {
            val count = classCounts[intent] ?: 1
            var centroidNormSq = 0.0
            for (i in 0 until vocabSize) {
                sumVec[i] /= count.toFloat()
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
            android.util.Log.d("PandaClassifier", "Trained on $docCount samples in ${durationMs}ms with vocab=${vocabulary.size}")
        } catch (_: Throwable) {
            // Unit test environment fallback
        }

        context?.let { saveModel() }
    }

    /**
     * Classifies an input text phrase.
     * @return ClassificationResult containing intentId and cosine confidence score (0.0 to 1.0)
     */
    fun classify(text: String): ClassificationResult {
        if (!isTrained || classCentroids.isEmpty()) {
            return ClassificationResult("unknown", 0.0)
        }

        val feats = extractFeatures(text)
        if (feats.isEmpty()) {
            return ClassificationResult("unknown", 0.0)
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
            return ClassificationResult("unknown", 0.0)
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

        return ClassificationResult(bestIntent, bestScore.coerceIn(0.0, 1.0))
    }

    private fun saveModel() {
        val ctx = context ?: return
        try {
            val file = File(ctx.filesDir, MODEL_FILE)
            val json = JSONObject()

            // Save vocabulary
            val vocabObj = JSONObject()
            vocabulary.forEach { (k, v) -> vocabObj.put(k, v) }
            json.put("vocabulary", vocabObj)

            // Save IDF
            val idfObj = JSONObject()
            idf.forEach { (k, v) -> idfObj.put(k, v) }
            json.put("idf", idfObj)

            // Save Centroids
            val centroidsObj = JSONObject()
            classCentroids.forEach { (intent, vec) ->
                val arr = JSONArray()
                vec.forEach { arr.put(it.toDouble()) }
                centroidsObj.put(intent, arr)
            }
            json.put("centroids", centroidsObj)

            file.writeText(json.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
        }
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
        } catch (_: Exception) {
        }
    }
}
