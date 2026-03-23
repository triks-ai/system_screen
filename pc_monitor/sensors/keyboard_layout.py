import ctypes
import logging

# Предварительная загрузка библиотеки
user32 = ctypes.WinDLL("user32", use_last_error=True)

# Соответствие Language ID (LANGID) к коду раскладки
LAYOUT_MAP = {
    0x0419: "RU",   # Русский
    0x0409: "EN",   # Английский
    0x0422: "UK",   # Украинский
    0x0423: "BE",   # Белорусский
    0x040C: "FR",   # Французский
    0x0407: "DE",   # Немецкий
    0x040A: "ES",   # Испанский
    0x0410: "IT",   # Итальянский
}

def get_keyboard_layout() -> str:
    """
    Возвращает код текущей раскладки клавиатуры активного окна.
    """
    try:
        # Получаем дескриптор активного окна
        hwnd = user32.GetForegroundWindow()
        if not hwnd:
            return "?"

        # Получаем ID потока этого окна
        tid = user32.GetWindowThreadProcessId(hwnd, None)
        if not tid:
            return "?"

        # Получаем раскладку (Handle к раскладке)
        hkl = user32.GetKeyboardLayout(tid)
        if not hkl:
            return "?"

        # Младшее слово (lower word) содержит Language ID
        lang_id = hkl & 0xFFFF
        
        return LAYOUT_MAP.get(lang_id, f"0x{lang_id:04X}")
        
    except Exception:
        return "?"