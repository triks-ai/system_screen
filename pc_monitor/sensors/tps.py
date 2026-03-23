import os
import re
from datetime import datetime

from config import LMSTUDIO_SERVER_LOGS_DIR

def get_value():
    base_dir = LMSTUDIO_SERVER_LOGS_DIR
    current_month = datetime.now().strftime("%Y-%m")
    today_str = datetime.now().strftime("%Y-%m-%d")
    
    log_dir = os.path.join(base_dir, current_month)
    if not os.path.exists(log_dir):
        return ""
    
    try:
        files = [f for f in os.listdir(log_dir) if f.startswith(today_str) and f.endswith(".log")]
        if not files: return ""
        
        log_path = os.path.join(log_dir, sorted(files)[-1])
        
        with open(log_path, "r", encoding="utf-8") as f:
            f.seek(0, os.SEEK_END)
            size = f.tell()
            f.seek(max(0, size - 4096)) # Скорость может быть чуть дальше в логе
            content = f.read()
            
            # Ищем последнее вхождение "tokens per second"
            tps_match = re.findall(r"(\d+\.\d+) tokens per second", content)
            if tps_match:
                return f"{tps_match[-1]} t/s"
            return ""
    except:
        return ""