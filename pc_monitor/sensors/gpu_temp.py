"""
Сбор температуры видеокарты.

Поддерживает:
- NVIDIA: через nvidia-smi (встроен в драйвер, приоритетный способ)
- AMD / прочие: возвращает None (fallback через OHM убран, чтобы не зависеть от GUI)
"""


def get_gpu_temp() -> int | None:
    """
    Возвращает температуру GPU в градусах Цельсия.
    NVIDIA: всегда используется nvidia-smi (приоритет).
    AMD/прочие: возвращает None (Android отобразит "—").
    При ошибке возвращает None.
    """
    temp = _try_nvidia_smi()
    if temp is not None:
        return temp
    return None


def _try_nvidia_smi() -> int | None:
    """NVIDIA GPU через nvidia-smi."""
    try:
        import subprocess
        result = subprocess.run(
            ["nvidia-smi", "--query-gpu=temperature.gpu", "--format=csv,noheader,nounits"],
            capture_output=True,
            text=True,
            timeout=5,
        )
        if result.returncode == 0 and result.stdout.strip():
            return int(result.stdout.strip().split("\n")[0].strip())
    except Exception:
        pass
    return None
