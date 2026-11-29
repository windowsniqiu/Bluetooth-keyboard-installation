package com.example.hid

enum class KeyCategory(val displayName: String) {
    LETTER("字母"),
    NUMBER("数字"),
    FUNCTION("功能 F1-F12"),
    NAVIGATION("导航与方向"),
    CONTROL("控制与符号"),
    NUMPAD("小键盘"),
    MEDIA("媒体控制")
}

data class HidKeySpec(
    val usageId: Int,
    val label: String,
    val shortLabel: String,
    val category: KeyCategory,
    val isConsumer: Boolean = false
)

object HidKeyCodes {
    // Modifier Bitmasks (Report ID 1, Byte 0)
    const val MOD_CTRL = 0x01
    const val MOD_SHIFT = 0x02
    const val MOD_ALT = 0x04
    const val MOD_GUI = 0x08

    // Mouse Button Bitmasks (Report ID 2, Byte 0)
    const val MOUSE_LEFT = 0x01
    const val MOUSE_RIGHT = 0x02
    const val MOUSE_MIDDLE = 0x04

    // Common Key Usage IDs (Usage Page 0x07)
    const val KEY_A = 0x04
    const val KEY_B = 0x05
    const val KEY_C = 0x06
    const val KEY_D = 0x07
    const val KEY_E = 0x08
    const val KEY_F = 0x09
    const val KEY_G = 0x0A
    const val KEY_H = 0x0B
    const val KEY_I = 0x0C
    const val KEY_J = 0x0D
    const val KEY_K = 0x0E
    const val KEY_L = 0x0F
    const val KEY_M = 0x10
    const val KEY_N = 0x11
    const val KEY_O = 0x12
    const val KEY_P = 0x13
    const val KEY_Q = 0x14
    const val KEY_R = 0x15
    const val KEY_S = 0x16
    const val KEY_T = 0x17
    const val KEY_U = 0x18
    const val KEY_V = 0x19
    const val KEY_W = 0x1A
    const val KEY_X = 0x1B
    const val KEY_Y = 0x1C
    const val KEY_Z = 0x1D

    const val KEY_1 = 0x1E
    const val KEY_2 = 0x1F
    const val KEY_3 = 0x20
    const val KEY_4 = 0x21
    const val KEY_5 = 0x22
    const val KEY_6 = 0x23
    const val KEY_7 = 0x24
    const val KEY_8 = 0x25
    const val KEY_9 = 0x26
    const val KEY_0 = 0x27

    const val KEY_ENTER = 0x28
    const val KEY_ESC = 0x29
    const val KEY_BACKSPACE = 0x2A
    const val KEY_TAB = 0x2B
    const val KEY_SPACE = 0x2C
    const val KEY_MINUS = 0x2D
    const val KEY_EQUAL = 0x2E
    const val KEY_LEFT_BRACKET = 0x2F
    const val KEY_RIGHT_BRACKET = 0x30
    const val KEY_BACKSLASH = 0x31
    const val KEY_SEMICOLON = 0x33
    const val KEY_APOSTROPHE = 0x34
    const val KEY_GRAVE = 0x35
    const val KEY_COMMA = 0x36
    const val KEY_DOT = 0x37
    const val KEY_SLASH = 0x38
    const val KEY_CAPS_LOCK = 0x39

    const val KEY_F1 = 0x3A
    const val KEY_F2 = 0x3B
    const val KEY_F3 = 0x3C
    const val KEY_F4 = 0x3D
    const val KEY_F5 = 0x3E
    const val KEY_F6 = 0x3F
    const val KEY_F7 = 0x40
    const val KEY_F8 = 0x41
    const val KEY_F9 = 0x42
    const val KEY_F10 = 0x43
    const val KEY_F11 = 0x44
    const val KEY_F12 = 0x45

    const val KEY_PRINT_SCREEN = 0x46
    const val KEY_SCROLL_LOCK = 0x47
    const val KEY_PAUSE = 0x48
    const val KEY_INSERT = 0x49
    const val KEY_HOME = 0x4A
    const val KEY_PAGE_UP = 0x4B
    const val KEY_DELETE = 0x4C
    const val KEY_END = 0x4D
    const val KEY_PAGE_DOWN = 0x4E
    const val KEY_RIGHT = 0x4F
    const val KEY_LEFT = 0x50
    const val KEY_DOWN = 0x51
    const val KEY_UP = 0x52

    const val KEY_NUM_LOCK = 0x53
    const val KEY_KP_DIV = 0x54
    const val KEY_KP_MUL = 0x55
    const val KEY_KP_SUB = 0x56
    const val KEY_KP_ADD = 0x57
    const val KEY_KP_ENTER = 0x58
    const val KEY_KP_1 = 0x59
    const val KEY_KP_2 = 0x5A
    const val KEY_KP_3 = 0x5B
    const val KEY_KP_4 = 0x5C
    const val KEY_KP_5 = 0x5D
    const val KEY_KP_6 = 0x5E
    const val KEY_KP_7 = 0x5F
    const val KEY_KP_8 = 0x60
    const val KEY_KP_9 = 0x61
    const val KEY_KP_0 = 0x62
    const val KEY_KP_DOT = 0x63
    const val KEY_MENU = 0x65

    // Consumer Control Usage IDs (Usage Page 0x0C)
    const val CONSUMER_BRIGHTNESS_UP = 0x006F
    const val CONSUMER_BRIGHTNESS_DOWN = 0x0070
    const val CONSUMER_NEXT_TRACK = 0x00B5
    const val CONSUMER_PREV_TRACK = 0x00B6
    const val CONSUMER_STOP = 0x00B7
    const val CONSUMER_PLAY_PAUSE = 0x00CD
    const val CONSUMER_MUTE = 0x00E2
    const val CONSUMER_VOLUME_UP = 0x00E9
    const val CONSUMER_VOLUME_DOWN = 0x00EA
    const val CONSUMER_CALCULATOR = 0x0192
    const val CONSUMER_SEARCH = 0x0221
    const val CONSUMER_HOME = 0x0223

    val ALL_KEYS: List<HidKeySpec> = buildList {
        // Letters A-Z
        for (i in 0..25) {
            val ch = ('A' + i).toString()
            add(HidKeySpec(KEY_A + i, ch, ch, KeyCategory.LETTER))
        }
        // Digits 1-9, 0
        for (i in 1..9) {
            add(HidKeySpec(KEY_1 + i - 1, i.toString(), i.toString(), KeyCategory.NUMBER))
        }
        add(HidKeySpec(KEY_0, "0", "0", KeyCategory.NUMBER))

        // Function F1-F12
        for (i in 1..12) {
            add(HidKeySpec(KEY_F1 + i - 1, "F$i", "F$i", KeyCategory.FUNCTION))
        }

        // Control & Symbols
        add(HidKeySpec(KEY_ENTER, "Enter", "↵", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_ESC, "Esc", "Esc", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_BACKSPACE, "Backspace", "⌫", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_TAB, "Tab", "⇥", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_SPACE, "Space", "空格", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_CAPS_LOCK, "CapsLock", "Caps", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_MINUS, "-", "-", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_EQUAL, "=", "=", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_LEFT_BRACKET, "[", "[", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_RIGHT_BRACKET, "]", "]", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_BACKSLASH, "\\", "\\", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_SEMICOLON, ";", ";", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_APOSTROPHE, "'", "'", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_GRAVE, "`", "`", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_COMMA, ",", ",", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_DOT, ".", ".", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_SLASH, "/", "/", KeyCategory.CONTROL))
        add(HidKeySpec(KEY_MENU, "Menu", "菜单", KeyCategory.CONTROL))

        // Navigation
        add(HidKeySpec(KEY_UP, "Up ↑", "↑", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_DOWN, "Down ↓", "↓", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_LEFT, "Left ←", "←", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_RIGHT, "Right →", "→", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_HOME, "Home", "Home", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_END, "End", "End", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_PAGE_UP, "PgUp", "PgUp", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_PAGE_DOWN, "PgDn", "PgDn", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_INSERT, "Insert", "Ins", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_DELETE, "Delete", "Del", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_PRINT_SCREEN, "PrtSc", "PrtSc", KeyCategory.NAVIGATION))
        add(HidKeySpec(KEY_PAUSE, "Pause", "Pause", KeyCategory.NAVIGATION))

        // Numpad
        add(HidKeySpec(KEY_NUM_LOCK, "NumLock", "Num", KeyCategory.NUMPAD))
        add(HidKeySpec(KEY_KP_DIV, "KP /", "/", KeyCategory.NUMPAD))
        add(HidKeySpec(KEY_KP_MUL, "KP *", "*", KeyCategory.NUMPAD))
        add(HidKeySpec(KEY_KP_SUB, "KP -", "-", KeyCategory.NUMPAD))
        add(HidKeySpec(KEY_KP_ADD, "KP +", "+", KeyCategory.NUMPAD))
        add(HidKeySpec(KEY_KP_ENTER, "KP Enter", "↵", KeyCategory.NUMPAD))
        for (i in 1..9) {
            add(HidKeySpec(KEY_KP_1 + i - 1, "KP $i", "$i", KeyCategory.NUMPAD))
        }
        add(HidKeySpec(KEY_KP_0, "KP 0", "0", KeyCategory.NUMPAD))
        add(HidKeySpec(KEY_KP_DOT, "KP .", ".", KeyCategory.NUMPAD))

        // Media Consumer Keys
        add(HidKeySpec(CONSUMER_PLAY_PAUSE, "播放/暂停", "⏯", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_NEXT_TRACK, "下一曲", "⏭", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_PREV_TRACK, "上一曲", "⏮", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_MUTE, "静音", "🔇", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_VOLUME_UP, "音量+", "🔊", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_VOLUME_DOWN, "音量-", "🔉", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_BRIGHTNESS_UP, "亮度+", "☀+", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_BRIGHTNESS_DOWN, "亮度-", "☀-", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_HOME, "浏览器主页", "主页", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_SEARCH, "系统搜索", "搜索", KeyCategory.MEDIA, isConsumer = true))
        add(HidKeySpec(CONSUMER_CALCULATOR, "计算器", "计算器", KeyCategory.MEDIA, isConsumer = true))
    }

    private val keyboardMap = ALL_KEYS.filter { !it.isConsumer }.associateBy { it.usageId }
    private val consumerMap = ALL_KEYS.filter { it.isConsumer }.associateBy { it.usageId }

    fun findKeyLabel(usageId: Int, consumerCode: Int = 0): String {
        if (consumerCode > 0) {
            return consumerMap[consumerCode]?.label ?: "Media(0x${consumerCode.toString(16)})"
        }
        return keyboardMap[usageId]?.label ?: if (usageId == 0) "无" else "Key(0x${usageId.toString(16)})"
    }

    fun formatModifierList(modifierMask: Int): List<String> = buildList {
        if ((modifierMask and MOD_CTRL) != 0) add("Ctrl")
        if ((modifierMask and MOD_SHIFT) != 0) add("Shift")
        if ((modifierMask and MOD_ALT) != 0) add("Alt")
        if ((modifierMask and MOD_GUI) != 0) add("Win")
    }

    fun formatShortcutLabel(modifierMask: Int, keyCode: Int, consumerCode: Int = 0): String {
        if (consumerCode > 0) {
            return findKeyLabel(0, consumerCode)
        }
        val mods = formatModifierList(modifierMask)
        val key = if (keyCode > 0) findKeyLabel(keyCode, 0) else ""
        return (mods + listOfNotNull(key.takeIf { it.isNotEmpty() })).joinToString(" + ").ifEmpty { "空" }
    }

    /**
     * Maps ASCII character to Pair(modifierMask, hidUsageId) for sequential text typing.
     */
    fun charToHidKey(ch: Char): Pair<Int, Int>? = when (ch) {
        in 'a'..'z' -> 0 to (KEY_A + (ch - 'a'))
        in 'A'..'Z' -> MOD_SHIFT to (KEY_A + (ch - 'A'))
        in '1'..'9' -> 0 to (KEY_1 + (ch - '1'))
        '0' -> 0 to KEY_0
        '!' -> MOD_SHIFT to KEY_1
        '@' -> MOD_SHIFT to KEY_2
        '#' -> MOD_SHIFT to KEY_3
        '$' -> MOD_SHIFT to KEY_4
        '%' -> MOD_SHIFT to KEY_5
        '^' -> MOD_SHIFT to KEY_6
        '&' -> MOD_SHIFT to KEY_7
        '*' -> MOD_SHIFT to KEY_8
        '(' -> MOD_SHIFT to KEY_9
        ')' -> MOD_SHIFT to KEY_0
        '\n' -> 0 to KEY_ENTER
        '\t' -> 0 to KEY_TAB
        ' ' -> 0 to KEY_SPACE
        '-' -> 0 to KEY_MINUS
        '_' -> MOD_SHIFT to KEY_MINUS
        '=' -> 0 to KEY_EQUAL
        '+' -> MOD_SHIFT to KEY_EQUAL
        '[' -> 0 to KEY_LEFT_BRACKET
        '{' -> MOD_SHIFT to KEY_LEFT_BRACKET
        ']' -> 0 to KEY_RIGHT_BRACKET
        '}' -> MOD_SHIFT to KEY_RIGHT_BRACKET
        '\\' -> 0 to KEY_BACKSLASH
        '|' -> MOD_SHIFT to KEY_BACKSLASH
        ';' -> 0 to KEY_SEMICOLON
        ':' -> MOD_SHIFT to KEY_SEMICOLON
        '\'' -> 0 to KEY_APOSTROPHE
        '"' -> MOD_SHIFT to KEY_APOSTROPHE
        '`' -> 0 to KEY_GRAVE
        '~' -> MOD_SHIFT to KEY_GRAVE
        ',' -> 0 to KEY_COMMA
        '<' -> MOD_SHIFT to KEY_COMMA
        '.' -> 0 to KEY_DOT
        '>' -> MOD_SHIFT to KEY_DOT
        '/' -> 0 to KEY_SLASH
        '?' -> MOD_SHIFT to KEY_SLASH
        else -> null
    }
}
