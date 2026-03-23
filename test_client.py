"""
Тестовый клиент для отладки Bluetooth-сервера.

Запускайте на другом ПК или эмуляторе с Bluetooth.
Подставьте MAC-адрес вашего ПК в PC_BLUETOOTH_ADDRESS.
"""

import socket
import sys

# MAC-адрес Bluetooth-адаптера ПК (формат "XX:XX:XX:XX:XX:XX")
# Узнать: Параметры Windows → Bluetooth → Дополнительные параметры Bluetooth
PC_BLUETOOTH_ADDRESS = "00:00:00:00:00:00"  # Замените на реальный
RFCOMM_CHANNELS = [4, 5, 6, 7, 8, 1, 2, 3]  # те же каналы, что и на сервере


def main():
    if PC_BLUETOOTH_ADDRESS == "00:00:00:00:00:00":
        print("Укажите MAC-адрес ПК в переменной PC_BLUETOOTH_ADDRESS")
        sys.exit(1)

    s = None
    for channel in RFCOMM_CHANNELS:
        s = socket.socket(socket.AF_BLUETOOTH, socket.SOCK_STREAM, socket.BTPROTO_RFCOMM)
        try:
            s.connect((PC_BLUETOOTH_ADDRESS, channel))
            print(f"Подключено (канал {channel}). Получение данных...")
            buf = b""
            while True:
                chunk = s.recv(1024)
                if not chunk:
                    break
                buf += chunk
                while b"\n" in buf:
                    line, buf = buf.split(b"\n", 1)
                    print(line.decode("utf-8", errors="replace"))
            break
        except Exception as e:
            try:
                s.close()
            except OSError:
                pass
            if channel == RFCOMM_CHANNELS[-1]:
                print(f"Ошибка: {e}")
                sys.exit(1)
    if s:
        try:
            s.close()
        except OSError:
            pass


if __name__ == "__main__":
    main()
