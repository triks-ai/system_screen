"""
Конфигурация системного монитора.

Интервал отправки данных (секунды), параметры Bluetooth и источники сенсоров.
"""

from __future__ import annotations

import json
import os
from pathlib import Path

# Интервал отправки JSON на смартфон, секунды
SEND_INTERVAL = 0.3

# RFCOMM-каналы для перебора (Windows часто резервирует канал 1)
# Сервер пробует по порядку, Android — тот же список
RFCOMM_CHANNELS = [4, 5, 6, 7, 8, 1, 2, 3]

# -------- CPU temp via OpenHardwareMonitor WMI --------

# Кэш CPU температуры, чтобы не дергать WMI слишком часто
CPU_CACHE_SECONDS = 1.0

# -------- NVIDIA GPU (без OHM) --------

NVIDIA_SMI_TIMEOUT_SECONDS = 3

# -------- LM Studio logs path (from settings file) --------
#
# Требование: путь к логам LM Studio не должен быть захардкожен в сенсорах.
# Пользователь может создать файл `pc_monitor/settings.json` и указать там путь.
#
# Пример:
# {
#   "lmstudio_server_logs_dir": "C:\\Users\\Alex\\.lmstudio\\server-logs"
# }

_DEFAULT_LMSTUDIO_LOGS_DIR = os.path.join(
    os.environ.get("USERPROFILE", r"C:\\Users\\User"),
    ".lmstudio",
    "server-logs",
)

_SETTINGS_PATH = Path(__file__).resolve().parent / "settings.json"
_lmstudio_logs_dir = _DEFAULT_LMSTUDIO_LOGS_DIR

if _SETTINGS_PATH.exists():
    try:
        _raw = _SETTINGS_PATH.read_text(encoding="utf-8")
        _settings = json.loads(_raw)
        val = _settings.get("lmstudio_server_logs_dir")
        if isinstance(val, str) and val.strip():
            _lmstudio_logs_dir = val.strip()
    except Exception:
        # Если настройки сломаны — работаем с дефолтом, сервер не должен падать.
        _lmstudio_logs_dir = _DEFAULT_LMSTUDIO_LOGS_DIR

# Папка, где лежат логи LM Studio
LMSTUDIO_SERVER_LOGS_DIR = _lmstudio_logs_dir
