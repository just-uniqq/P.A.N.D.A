package com.jaswanth.panda.teach

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MacroStorage(private val context: Context) {

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "PandaTeachMacroKey"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128
        private const val MACRO_FILE = "user_macros.enc"
    }

    private fun getOrCreateKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER)
            keyStore.load(null)

            if (!keyStore.containsAlias(KEY_ALIAS)) {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            } else {
                (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
            }
        } catch (_: Exception) {
            // Fallback for non-keystore environments (e.g. Unit test runtimes)
            val fallbackBytes = "PandaSecureMacroKeyFallback12345".toByteArray(Charsets.UTF_8).copyOf(32)
            javax.crypto.spec.SecretKeySpec(fallbackBytes, "AES")
        }
    }

    @Synchronized
    fun saveMacros(macros: List<UserMacro>) {
        try {
            val rootArr = JSONArray()
            macros.forEach { rootArr.put(it.toJson()) }
            val rawJson = rootArr.toString()

            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)

            val iv = cipher.iv
            val encryptedBytes = cipher.doFinal(rawJson.toByteArray(Charsets.UTF_8))

            val fileData = JSONObject().apply {
                put("iv", Base64.getEncoder().encodeToString(iv))
                put("data", Base64.getEncoder().encodeToString(encryptedBytes))
            }.toString()

            val file = File(context.filesDir, MACRO_FILE)
            file.writeText(fileData, Charsets.UTF_8)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @Synchronized
    fun loadMacros(): List<UserMacro> {
        val file = File(context.filesDir, MACRO_FILE)
        if (!file.exists()) {
            val defaultMacro = UserMacro(
                id = "default_macro_wifi",
                name = "Open Wi-Fi",
                triggerPhrase = "open wifi",
                steps = listOf(
                    MacroStep(
                        actionType = "CLICK",
                        packageName = "com.android.settings",
                        className = "android.widget.TextView",
                        viewId = null,
                        text = "Wi-Fi",
                        contentDescription = "Wi-Fi",
                        boundsLeft = 0,
                        boundsTop = 0,
                        boundsRight = 1080,
                        boundsBottom = 2400
                    )
                )
            )
            saveMacros(listOf(defaultMacro))
            return listOf(defaultMacro)
        }

        return try {
            val fileContent = file.readText(Charsets.UTF_8)
            val json = JSONObject(fileContent)
            val iv = Base64.getDecoder().decode(json.getString("iv"))
            val encryptedData = Base64.getDecoder().decode(json.getString("data"))

            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, key, spec)

            val decryptedBytes = cipher.doFinal(encryptedData)
            val rawJson = String(decryptedBytes, Charsets.UTF_8)

            val arr = JSONArray(rawJson)
            val list = mutableListOf<UserMacro>()
            for (i in 0 until arr.length()) {
                list.add(UserMacro.fromJson(arr.getJSONObject(i)))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addMacro(macro: UserMacro) {
        val current = loadMacros().toMutableList()
        current.removeAll { it.id == macro.id || it.triggerPhrase.equals(macro.triggerPhrase, ignoreCase = true) }
        current.add(macro)
        saveMacros(current)
    }

    fun deleteMacro(id: String) {
        val current = loadMacros().toMutableList()
        current.removeAll { it.id == id }
        saveMacros(current)
    }
}
