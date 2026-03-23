from __future__ import annotations

import logging
import time

try:
    import wmi  # type: ignore
except ModuleNotFoundError:  # pragma: no cover
    wmi = None

from config import (
    CPU_CACHE_SECONDS,
)

logger = logging.getLogger(__name__)

# --- cache for WMI result ---
_LAST_TS: float | None = None
_LAST_VALUE: int | None = None

# Глобальный кеш для интерфейса WMI, чтобы не переподключаться каждый раз
_WMI_CACHE = None

def _get_cpu_temp_from_ohm_wmi() -> int | None:
    """
    Получает температуру CPU из OpenHardwareMonitor через WMI.
    Приоритет отдается датчикам с именами 'CPU Core' или 'Package'.
    """
    global _WMI_CACHE
    try:
        if wmi is None:
            return None

        if _WMI_CACHE is None:
            _WMI_CACHE = wmi.WMI(namespace=r"root\OpenHardwareMonitor")

        sensors = _WMI_CACHE.Sensor(SensorType="Temperature")
        fallback_temps: list[int] = []

        for s in sensors:
            try:
                name = str(s.Name).upper()
                if "GPU" in name:
                    continue

                val = s.Value
                if val is None:
                    continue

                clean_val = float(str(val).replace(",", "."))

                # Приоритет: CPU Core / Package
                if "CPU CORE" in name or "PACKAGE" in name:
                    if 20 < clean_val < 105:
                        return int(clean_val)

                # Фоллбек: адекватные температуры
                if 20 < clean_val < 95:
                    fallback_temps.append(int(clean_val))
            except (ValueError, TypeError):
                continue

        return max(fallback_temps) if fallback_temps else None
    except Exception:
        _WMI_CACHE = None
        return None


def get_cpu_temp() -> int | None:
    global _LAST_TS, _LAST_VALUE

    now = time.time()
    if _LAST_TS is not None and (_LAST_TS + CPU_CACHE_SECONDS) > now:
        return _LAST_VALUE

    temp_c = _get_cpu_temp_from_ohm_wmi()

    _LAST_TS = now
    _LAST_VALUE = temp_c
    return temp_c