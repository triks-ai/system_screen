"""
RFCOMM Bluetooth сервер для отправки JSON-метрик на смартфон.

Использует ТОЛЬКО встроенный socket.AF_BLUETOOTH (Python 3.9+) — pybluez НЕ требуется.
ПК выступает сервером, смартфон подключается как клиент.
"""

import json
import logging
import socket
import sys
import time

from config import RFCOMM_CHANNELS, SEND_INTERVAL

logger = logging.getLogger(__name__)


def _get_local_bluetooth_address() -> str | None:
    """Возвращает MAC-адрес локального Bluetooth-адаптера (Windows)."""
    try:
        import subprocess
        result = subprocess.run(
            [
                "powershell", "-NoProfile", "-Command",
                "(Get-NetAdapter -ErrorAction SilentlyContinue | "
                "Where-Object { $_.InterfaceDescription -match 'Bluetooth' }).MacAddress"
            ],
            capture_output=True, text=True, timeout=5
        )
        if result.returncode == 0 and result.stdout.strip():
            mac = result.stdout.strip().replace("-", ":")
            if len(mac) == 17 and mac.count(":") == 5:
                return mac
    except Exception:
        pass
    return None


def _check_bluetooth_support() -> None:
    """Проверяет наличие поддержки AF_BLUETOOTH в стандартном socket."""
    if not hasattr(socket, "AF_BLUETOOTH"):
        logger.error("Ошибка: socket.AF_BLUETOOTH недоступен в данной сборке Python.")
        logger.error("Используйте официальную сборку Python 3.9+ для Windows с python.org")
        sys.exit(1)


def _safe_call(name: str, fn, default):
    """Защита от падений конкретного сенсора — сервер продолжает работать."""
    try:
        return fn()
    except Exception:
        logger.exception("Ошибка сенсора %s", name)
        return default


def _collect_metrics() -> dict:
    """Собирает все метрики в один словарь."""
    from sensors.cpu_temp import get_cpu_temp
    from sensors.gpu_temp import get_gpu_temp
    from sensors.keyboard_layout import get_keyboard_layout
    # Добавляем импорты наших новых модулей
    from sensors.lms_works import get_value as get_ai_status
    from sensors.tps import get_value as get_ai_tps

    cpu_temp = _safe_call("cpu_temp", get_cpu_temp, None)
    gpu_temp = _safe_call("gpu_temp", get_gpu_temp, None)
    keyboard_layout = _safe_call("keyboard_layout", get_keyboard_layout, "?")

    ai_status = _safe_call("ai_status", get_ai_status, "Ожидание")
    ai_tps = _safe_call("ai_tps", get_ai_tps, "")

    return {
        "cpu_temp": cpu_temp,
        "gpu_temp": gpu_temp,
        "keyboard_layout": keyboard_layout,
        "ai_status": ai_status,
        "ai_tps": ai_tps,
        "timestamp": int(time.time()),
    }


def _create_server_socket() -> tuple[socket.socket, int]:
    """Создаёт и привязывает RFCOMM-сокет. Пробует разные каналы из-за WinError 10013."""
    bind_addrs = []
    local_mac = _get_local_bluetooth_address()
    if local_mac:
        bind_addrs.append((local_mac, "локальный MAC"))
    bind_addrs.append((socket.BDADDR_ANY, "BDADDR_ANY"))

    for channel in RFCOMM_CHANNELS:
        for addr, addr_desc in bind_addrs:
            s = socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM)
            try:
                s.bind((addr, channel))
                s.listen(1)
                return s, channel
            except OSError:
                try:
                    s.close()
                except OSError:
                    pass
                continue

    raise OSError(
        "Не удалось привязаться ни к одному RFCOMM-каналу (WinError 10013). "
        "Проверьте: 1) Закройте др. приложения, использующие Bluetooth; "
        "2) Перезапустите ПК; 3) Запустите от имени администратора."
    )


def run_server():
    """Основной цикл: ждём клиента, отправляем JSON с интервалом SEND_INTERVAL."""
    _check_bluetooth_support()
    server = None
    channel_used = 0
    try:
        server, channel_used = _create_server_socket()
        logger.info("Сервер запущен. Ожидание подключения на канале RFCOMM %s...", channel_used)
        logger.info("(Сопрягите ПК и смартфон в настройках Bluetooth Windows)")

        while True:
            client, addr = server.accept()
            logger.info("Подключено: %s", addr)

            try:
                while True:
                    try:
                        data = _collect_metrics()
                        line = json.dumps(data, ensure_ascii=False) + "\n"
                        client.send(line.encode("utf-8"))
                    except Exception:
                        logger.exception("Ошибка отправки данных клиенту. Разрываем соединение.")
                        break
                    time.sleep(SEND_INTERVAL)
            except (ConnectionResetError, BrokenPipeError, OSError) as e:
                logger.warning("Соединение разорвано: %s", e)
            finally:
                try:
                    client.close()
                except OSError:
                    pass
            logger.info("Ожидание повторного подключения...")
    except KeyboardInterrupt:
        logger.info("Остановка сервера.")
    finally:
        if server:
            try:
                server.close()
            except OSError:
                pass


if __name__ == "__main__":
    if sys.platform != "win32":
        logger.error("Скрипт предназначен для Windows.")
        sys.exit(1)
    run_server()
