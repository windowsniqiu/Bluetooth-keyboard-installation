package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object ScriptCodec {
    fun encodeSingle(item: MacroScriptWithSteps): String {
        return scriptToJson(item).toString(2)
    }

    fun encodeList(items: List<MacroScriptWithSteps>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val array = JSONArray()
        items.forEach { array.put(scriptToJson(it)) }
        root.put("scripts", array)
        return root.toString(2)
    }

    fun decodeScripts(rawJson: String): List<Pair<MacroScriptEntity, List<MacroStepEntity>>> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            if (trimmed.startsWith("[")) {
                val array = JSONArray(trimmed)
                buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(jsonToScript(it)) }
                    }
                }
            } else {
                val obj = JSONObject(trimmed)
                val scriptsArray = obj.optJSONArray("scripts")
                if (scriptsArray != null) {
                    buildList {
                        for (i in 0 until scriptsArray.length()) {
                            scriptsArray.optJSONObject(i)?.let { add(jsonToScript(it)) }
                        }
                    }
                } else {
                    listOf(jsonToScript(obj))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun scriptToJson(item: MacroScriptWithSteps): JSONObject {
        val obj = JSONObject()
        obj.put("id", item.script.id)
        obj.put("name", item.script.name)
        obj.put("description", item.script.description)
        obj.put("repeatCount", item.script.repeatCount)
        obj.put("defaultStepDelayMs", item.script.defaultStepDelayMs)
        obj.put("speedMultiplier", item.script.speedMultiplier.toDouble())
        val stepsArray = JSONArray()
        item.orderedSteps.forEach { step ->
            val s = JSONObject()
            s.put("stepType", step.stepType)
            s.put("label", step.label)
            s.put("modifierMask", step.modifierMask)
            s.put("hidKeyCode", step.hidKeyCode)
            s.put("consumerCode", step.consumerCode)
            s.put("textContent", step.textContent)
            s.put("delayAfterMs", step.delayAfterMs)
            s.put("holdMs", step.holdMs)
            s.put("pauseBefore", step.pauseBefore)
            stepsArray.put(s)
        }
        obj.put("steps", stepsArray)
        return obj
    }

    private fun jsonToScript(obj: JSONObject): Pair<MacroScriptEntity, List<MacroStepEntity>> {
        val name = obj.optString("name").trim().ifEmpty { "导入脚本" }
        val description = obj.optString("description", "")
        val repeatCount = obj.optInt("repeatCount", 1).coerceIn(0, 999)
        val defaultDelay = obj.optInt("defaultStepDelayMs", 120).coerceIn(10, 10000)
        val speedMultiplier = obj.optDouble("speedMultiplier", 1.0).toFloat().coerceIn(0.2f, 5.0f)
        val script = MacroScriptEntity(
            name = name,
            description = description,
            repeatCount = repeatCount,
            defaultStepDelayMs = defaultDelay,
            speedMultiplier = speedMultiplier
        )
        val stepsArray = obj.optJSONArray("steps") ?: JSONArray()
        val steps = buildList {
            for (i in 0 until stepsArray.length()) {
                val s = stepsArray.optJSONObject(i) ?: continue
                add(
                    MacroStepEntity(
                        scriptId = 0L,
                        stepOrder = i,
                        stepType = MacroStepType.fromRaw(s.optString("stepType")).raw,
                        label = s.optString("label").ifBlank { "步骤 ${i + 1}" },
                        modifierMask = s.optInt("modifierMask", 0),
                        hidKeyCode = s.optInt("hidKeyCode", 0),
                        consumerCode = s.optInt("consumerCode", 0),
                        textContent = s.optString("textContent", ""),
                        delayAfterMs = s.optInt("delayAfterMs", defaultDelay).coerceIn(0, 60000),
                        holdMs = s.optInt("holdMs", 30).coerceIn(0, 5000),
                        pauseBefore = s.optBoolean("pauseBefore", false)
                    )
                )
            }
        }
        return script to steps
    }
}
