"""
Системный монитор — отправка метрик ПК на смартфон по Bluetooth.

Запуск: python main.py

Требования:
- Windows 10, Python 3.9+
- Сопряжение ПК и смартфона в настройках Bluetooth
- OpenHardwareMonitor (для CPU) — https://openhardwaremonitor.org/
- NVIDIA GPU — достаточно драйвера (nvidia-smi), pybluez НЕ требуется
"""

from __future__ import annotations

import argparse
import logging

from bluetooth_server import run_server

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Системный монитор (PC -> Android по Bluetooth RFCOMM).")
    parser.add_argument(
        "--log-level",
        default="INFO",
        help="Уровень логов: DEBUG/INFO/WARNING/ERROR (по умолчанию INFO)",
    )
    # Сохраняем совместимость с тем, что батник/старый README передаёт этот флаг
    parser.add_argument("--system-screen", action="store_true", help="Лишний флаг для совместимости. Игнорируется.")
    args = parser.parse_args()

    level_str = str(args.log_level).upper()
    level = getattr(logging, level_str, logging.INFO)
    logging.basicConfig(level=level, format="%(asctime)s [%(levelname)s] %(name)s: %(message)s")

    run_server()
