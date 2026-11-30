package com.example.data

import com.example.hid.HidKeyCodes
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class PadOrientation(val raw: String, val label: String) {
    LANDSCAPE("LANDSCAPE", "横屏"),
    PORTRAIT("PORTRAIT", "竖屏"),
    AUTO("AUTO", "跟随系统");

    companion object {
        fun fromRaw(raw: String?): PadOrientation =
            entries.firstOrNull { it.raw == raw } ?: LANDSCAPE
    }
}

enum class PadControlType(val raw: String, val label: String) {
    KEY_BUTTON("KEY_BUTTON", "键盘按键"),
    MOUSE_BUTTON("MOUSE_BUTTON", "鼠标按键"),
    DPAD("DPAD", "十字方向键"),
    JOYSTICK("JOYSTICK", "虚拟摇杆"),
    TOUCH_AIM("TOUCH_AIM", "视角滑动区");

    companion object {
        fun fromRaw(raw: String?): PadControlType =
            entries.firstOrNull { it.raw == raw } ?: KEY_BUTTON
    }
}

enum class PadControlShape(val raw: String, val label: String) {
    CIRCLE("CIRCLE", "圆形"),
    ROUNDED_RECT("ROUNDED_RECT", "圆角矩形"),
    PILL("PILL", "胶囊");

    companion object {
        fun fromRaw(raw: String?): PadControlShape =
            entries.firstOrNull { it.raw == raw } ?: CIRCLE
    }
}

enum class PadTriggerMode(val raw: String, val label: String) {
    HOLD("HOLD", "按住生效"),
    TOGGLE("TOGGLE", "点按锁定"),
    TURBO("TURBO", "按住连发");

    companion object {
        fun fromRaw(raw: String?): PadTriggerMode =
            entries.firstOrNull { it.raw == raw } ?: HOLD
    }
}

enum class PadColorTag(val raw: String, val label: String) {
    PRIMARY("PRIMARY", "主题色"),
    CYAN("CYAN", "青蓝"),
    EMERALD("EMERALD", "翠绿"),
    AMBER("AMBER", "琥珀"),
    CRIMSON("CRIMSON", "朱红"),
    VIOLET("VIOLET", "紫罗兰"),
    SLATE("SLATE", "中性灰");

    companion object {
        fun fromRaw(raw: String?): PadColorTag =
            entries.firstOrNull { it.raw == raw } ?: PRIMARY
    }
}

data class PadControlSpec(
    val uid: String = UUID.randomUUID().toString(),
    val type: PadControlType = PadControlType.KEY_BUTTON,
    val label: String = "A",
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.5f,
    val widthDp: Float = 68f,
    val heightDp: Float = 68f,
    val shape: PadControlShape = PadControlShape.CIRCLE,
    val colorTag: PadColorTag = PadColorTag.PRIMARY,
    val alpha: Float = 0.88f,
    val triggerMode: PadTriggerMode = PadTriggerMode.HOLD,
    val modifierMask: Int = 0,
    val hidKeyCode: Int = HidKeyCodes.KEY_SPACE,
    val mouseButtonMask: Int = HidKeyCodes.MOUSE_LEFT,
    val upKeyCode: Int = HidKeyCodes.KEY_W,
    val downKeyCode: Int = HidKeyCodes.KEY_S,
    val leftKeyCode: Int = HidKeyCodes.KEY_A,
    val rightKeyCode: Int = HidKeyCodes.KEY_D,
    val joystickMouseAim: Boolean = false,
    val sensitivity: Float = 1.6f
)

object CustomPadCodec {
    fun decodeControls(json: String): List<PadControlSpec> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        PadControlSpec(
                            uid = obj.optString("uid").ifBlank { UUID.randomUUID().toString() },
                            type = PadControlType.fromRaw(obj.optString("type")),
                            label = obj.optString("label", ""),
                            xRatio = obj.optDouble("xRatio", 0.5).toFloat().coerceIn(0.03f, 0.97f),
                            yRatio = obj.optDouble("yRatio", 0.5).toFloat().coerceIn(0.05f, 0.95f),
                            widthDp = obj.optDouble("widthDp", 68.0).toFloat().coerceIn(38f, 260f),
                            heightDp = obj.optDouble("heightDp", 68.0).toFloat().coerceIn(38f, 260f),
                            shape = PadControlShape.fromRaw(obj.optString("shape")),
                            colorTag = PadColorTag.fromRaw(obj.optString("colorTag")),
                            alpha = obj.optDouble("alpha", 0.88).toFloat().coerceIn(0.2f, 1.0f),
                            triggerMode = PadTriggerMode.fromRaw(obj.optString("triggerMode")),
                            modifierMask = obj.optInt("modifierMask", 0),
                            hidKeyCode = obj.optInt("hidKeyCode", HidKeyCodes.KEY_SPACE),
                            mouseButtonMask = obj.optInt("mouseButtonMask", HidKeyCodes.MOUSE_LEFT),
                            upKeyCode = obj.optInt("upKeyCode", HidKeyCodes.KEY_W),
                            downKeyCode = obj.optInt("downKeyCode", HidKeyCodes.KEY_S),
                            leftKeyCode = obj.optInt("leftKeyCode", HidKeyCodes.KEY_A),
                            rightKeyCode = obj.optInt("rightKeyCode", HidKeyCodes.KEY_D),
                            joystickMouseAim = obj.optBoolean("joystickMouseAim", false),
                            sensitivity = obj.optDouble("sensitivity", 1.6).toFloat().coerceIn(0.4f, 4.0f)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeControls(controls: List<PadControlSpec>): String {
        val array = JSONArray()
        controls.forEach { c ->
            val obj = JSONObject()
            obj.put("uid", c.uid)
            obj.put("type", c.type.raw)
            obj.put("label", c.label)
            obj.put("xRatio", c.xRatio.toDouble())
            obj.put("yRatio", c.yRatio.toDouble())
            obj.put("widthDp", c.widthDp.toDouble())
            obj.put("heightDp", c.heightDp.toDouble())
            obj.put("shape", c.shape.raw)
            obj.put("colorTag", c.colorTag.raw)
            obj.put("alpha", c.alpha.toDouble())
            obj.put("triggerMode", c.triggerMode.raw)
            obj.put("modifierMask", c.modifierMask)
            obj.put("hidKeyCode", c.hidKeyCode)
            obj.put("mouseButtonMask", c.mouseButtonMask)
            obj.put("upKeyCode", c.upKeyCode)
            obj.put("downKeyCode", c.downKeyCode)
            obj.put("leftKeyCode", c.leftKeyCode)
            obj.put("rightKeyCode", c.rightKeyCode)
            obj.put("joystickMouseAim", c.joystickMouseAim)
            obj.put("sensitivity", c.sensitivity.toDouble())
            array.put(obj)
        }
        return array.toString()
    }

    fun padToJson(pad: CustomPadEntity): JSONObject {
        val obj = JSONObject()
        obj.put("id", pad.id)
        obj.put("name", pad.name)
        obj.put("orientationMode", PadOrientation.fromRaw(pad.orientationMode).raw)
        val normalizedControls = encodeControls(decodeControls(pad.controlsJson))
        obj.put("controls", JSONArray(normalizedControls))
        return obj
    }

    fun encodeSinglePad(pad: CustomPadEntity): String {
        return padToJson(pad).toString(2)
    }

    fun encodePadList(pads: List<CustomPadEntity>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val array = JSONArray()
        pads.forEach { array.put(padToJson(it)) }
        root.put("pads", array)
        return root.toString(2)
    }

    fun decodePads(rawJson: String): List<CustomPadEntity> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            if (trimmed.startsWith("[")) {
                val array = JSONArray(trimmed)
                buildList {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let { add(jsonToPad(it)) }
                    }
                }
            } else {
                val obj = JSONObject(trimmed)
                val padsArray = obj.optJSONArray("pads")
                if (padsArray != null) {
                    buildList {
                        for (i in 0 until padsArray.length()) {
                            padsArray.optJSONObject(i)?.let { add(jsonToPad(it)) }
                        }
                    }
                } else {
                    listOf(jsonToPad(obj))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun jsonToPad(obj: JSONObject): CustomPadEntity {
        val name = obj.optString("name").trim().ifEmpty { "导入键位" }
        val orientationMode = PadOrientation.fromRaw(obj.optString("orientationMode")).raw
        val controlsRaw = obj.optJSONArray("controls")?.toString()
            ?: obj.optString("controlsJson").ifBlank { "[]" }
        val validatedControls = encodeControls(decodeControls(controlsRaw))
        return CustomPadEntity(
            name = name,
            orientationMode = orientationMode,
            controlsJson = validatedControls
        )
    }
}
