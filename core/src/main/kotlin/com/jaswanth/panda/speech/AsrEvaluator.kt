package com.jaswanth.panda.speech

/**
 * Evaluates ASR transcription accuracy (WER, CER) separately from
 * downstream command-intent accuracy, broken down per AsrLanguage.
 */
object AsrEvaluator {

    data class EvalSample(
        val speakerId: String,
        val language: AsrLanguage,
        val referenceTranscript: String,
        val hypothesisTranscript: String,
        val expectedIntentId: String,
        val predictedIntentId: String
    )

    data class LanguageMetrics(
        val language: AsrLanguage,
        val sampleCount: Int,
        val wer: Double,
        val cer: Double,
        val intentAccuracy: Double
    )

    data class EvalReport(
        val totalSamples: Int,
        val overallWer: Double,
        val overallCer: Double,
        val overallIntentAccuracy: Double,
        val perLanguage: Map<AsrLanguage, LanguageMetrics>
    )

    fun computeWer(reference: String, hypothesis: String): Double {
        val refWords = reference.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val hypWords = hypothesis.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (refWords.isEmpty()) return if (hypWords.isEmpty()) 0.0 else 1.0
        return levenshtein(refWords, hypWords).toDouble() / refWords.size.toDouble()
    }

    fun computeCer(reference: String, hypothesis: String): Double {
        val refChars = reference.trim().lowercase().toList()
        val hypChars = hypothesis.trim().lowercase().toList()
        if (refChars.isEmpty()) return if (hypChars.isEmpty()) 0.0 else 1.0
        return levenshtein(refChars, hypChars).toDouble() / refChars.size.toDouble()
    }

    fun evaluate(samples: List<EvalSample>): EvalReport {
        if (samples.isEmpty()) {
            return EvalReport(0, 0.0, 0.0, 0.0, emptyMap())
        }

        val grouped = samples.groupBy { it.language }
        val perLang = linkedMapOf<AsrLanguage, LanguageMetrics>()

        for ((lang, group) in grouped) {
            val avgWer = group.map { computeWer(it.referenceTranscript, it.hypothesisTranscript) }.average()
            val avgCer = group.map { computeCer(it.referenceTranscript, it.hypothesisTranscript) }.average()
            val intentAcc = group.count { it.expectedIntentId == it.predictedIntentId }.toDouble() / group.size.toDouble()
            perLang[lang] = LanguageMetrics(
                language = lang,
                sampleCount = group.size,
                wer = avgWer,
                cer = avgCer,
                intentAccuracy = intentAcc
            )
        }

        val overallWer = samples.map { computeWer(it.referenceTranscript, it.hypothesisTranscript) }.average()
        val overallCer = samples.map { computeCer(it.referenceTranscript, it.hypothesisTranscript) }.average()
        val overallIntent = samples.count { it.expectedIntentId == it.predictedIntentId }.toDouble() / samples.size.toDouble()

        return EvalReport(
            totalSamples = samples.size,
            overallWer = overallWer,
            overallCer = overallCer,
            overallIntentAccuracy = overallIntent,
            perLanguage = perLang
        )
    }

    fun hasSpeakerLeakage(trainSpeakers: Set<String>, testSpeakers: Set<String>): Boolean {
        return trainSpeakers.intersect(testSpeakers).isNotEmpty()
    }

    private fun <T> levenshtein(a: List<T>, b: List<T>): Int {
        val dp = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in 0..a.size) dp[i][0] = i
        for (j in 0..b.size) dp[0][j] = j
        for (i in 1..a.size) {
            for (j in 1..b.size) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[a.size][b.size]
    }
}
