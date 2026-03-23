import os
from datetime import datetime

from config import LMSTUDIO_SERVER_LOGS_DIR

def get_value():
    base_dir = LMSTUDIO_SERVER_LOGS_DIR
    current_month = datetime.now().strftime("%Y-%m")
    today_str = datetime.now().strftime("%Y-%m-%d")
    
    log_dir = os.path.join(base_dir, current_month)
    if not os.path.exists(log_dir):
        return "Ожидание"
    
    try:
        files = [f for f in os.listdir(log_dir) if f.startswith(today_str) and f.endswith(".log")]
        if not files: return "Ожидание"
        
        log_path = os.path.join(log_dir, sorted(files)[-1])
        
        with open(log_path, "r", encoding="utf-8") as f:
            f.seek(0, os.SEEK_END)
            size = f.tell()
            # Берем хвост лога
            f.seek(max(0, size - 2048)) 
            last_lines = f.read()
            
            # Проверка: если есть прогресс, но нет сообщения о финале
            if "Prompt processing progress" in last_lines and "Finished streaming" not in last_lines:
                return "Генерация..."
            return "Ожидание"
    except:
        return "Ошибка"