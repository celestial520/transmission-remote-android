package com.transmission.remote.core.data

import com.transmission.remote.core.model.AppPreferences
import com.transmission.remote.core.model.ServerConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AppBackup(
    val version: Int = 1,
    val appName: String = "Transmission",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val servers: List<ServerConfig> = emptyList(),
    val activeServerId: String? = null,
    val preferences: AppPreferences = AppPreferences()
)

object AppBackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun encode(backup: AppBackup): String = json.encodeToString(backup)

    fun decode(rawJson: String): Result<AppBackup> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.startsWith("{") && trimmed.endsWith("}")) {
                "备份文件不是有效的 JSON 对象"
            }
            val parsed = json.decodeFromString<AppBackup>(trimmed)
            require(parsed.version >= 1) { "不支持的备份格式版本" }
            parsed
        }
    }
}
