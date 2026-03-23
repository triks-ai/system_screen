package ru.systemmonitor.pc

import org.json.JSONObject

/**
 * Данные системного монитора с ПК.
 */
data class MonitorData(
    val cpuTemp: Int?,
    val gpuTemp: Int?,
    val keyboardLayout: String,
    val aiStatus: String,    // ДОБАВЛЕНО
    val aiTps: String,       // ДОБАВЛЕНО
    val timestamp: Long
) {
    companion object {
        fun fromJson(json: String): MonitorData? {
            return try {
                val obj = JSONObject(json)
                
                fun optIntOrNull(key: String): Int? = when {
                    !obj.has(key) || obj.isNull(key) -> null
                    else -> obj.opt(key)?.let { (it as? Number)?.toInt() }
                }

                MonitorData(
                    cpuTemp = optIntOrNull("cpu_temp"),
                    gpuTemp = optIntOrNull("gpu_temp"),
                    keyboardLayout = obj.optString("keyboard_layout", "?"),
                    // Читаем новые поля из JSON, который шлет Python
                    aiStatus = obj.optString("ai_status", "Ожидание"),
                    aiTps = obj.optString("ai_tps", ""),
                    timestamp = obj.optLong("timestamp", 0L)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}