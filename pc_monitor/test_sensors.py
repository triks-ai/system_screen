"""
Тест сенсоров без Bluetooth.
Проверяет, что возвращают cpu_temp, gpu_temp, keyboard_layout.
"""

import json
import time

from bluetooth_server import _collect_metrics

if __name__ == "__main__":
    print("Тест сенсоров (3 итерации по 1.5 с):\n")
    for i in range(3):
        data = _collect_metrics()
        print(json.dumps(data, ensure_ascii=False, indent=2))
        if i < 2:
            time.sleep(1.5)
        print()
