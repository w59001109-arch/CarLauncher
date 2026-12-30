#!/usr/bin/env python3
"""Optional PC tool. Only adjust the AMap display override on one paired device."""
import argparse
import re
import shutil
import subprocess
import sys

PACKAGE = "com.autonavi.minimap"
CHANGE = "ALWAYS_SANDBOX_DISPLAY_APIS"
CHANGE_ID = "185004937"


def select_device(listing, serial):
    devices = [line.split()[0] for line in listing.splitlines()
               if len(line.split()) >= 2 and line.split()[1] == "device"]
    if serial:
        if serial not in devices:
            raise ValueError("指定的裝置未連線或尚未授權。")
        return serial
    if len(devices) != 1:
        raise ValueError("請只連一台已授權的車機，或用 --serial 指定 adb devices 中的序號。")
    return devices[0]


def override(dump):
    lines = [line for line in dump.splitlines()
             if re.search(r"\b"+CHANGE+r"\b", line) and re.search(r"\b"+CHANGE_ID+r"\b", line)]
    if len(lines) != 1:
        raise ValueError("找不到這個相容選項或無法判讀，請維持內建地圖或全螢幕。")
    line = lines[0]
    # Examine effective overrides only, not raw values for another app/version.
    group = re.search(r"\bpackageOverrides\s*=\s*\{([^}]*)\}", line)
    if group:
        for entry in group.group(1).split(","):
            name, _, flag = entry.strip().partition("=")
            if name.strip() == PACKAGE:
                if flag.strip() in ("true", "false"):
                    return flag.strip() == "true"
                raise ValueError("無法確認高德現有設定，停止變更。")
    if PACKAGE in line:
        raise ValueError("偵測到其他高德規則，保留車機原設定。")
    return None


def run(*args):
    result = subprocess.run(list(args), stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                            timeout=18, encoding="utf-8", errors="replace")
    if result.returncode != 0:
        raise ValueError("ADB 執行失敗，請確認授權和車機連線。")
    return result.stdout


def execute(action, serial=None, command=run, confirm=input):
    adb = shutil.which("adb") or "adb"
    serial = select_device(command(adb, "devices"), serial)
    def shell(*args):
        return command(adb, "-s", serial, "shell", *args)
    print("裝置", serial, shell("getprop", "ro.product.model").strip())
    if "package:" not in shell("pm", "path", PACKAGE):
        raise ValueError("找不到手機版高德地圖，未變更任何設定。")
    def current():
        return override(shell("dumpsys", "platform_compat"))
    before = current()
    print("高德顯示覆寫", {None:"系統預設", True:"已開啟", False:"已明確停用"}[before])
    if action == "check":
        return
    if before is False:
        raise ValueError("車機原本已明確停用此選項，工具不會覆蓋。")
    target = True if action == "apply" else None
    if before is target:
        print("不需要變更。")
        return
    print("即將"+("啟用高德顯示修正" if target else "清除高德顯示覆寫並恢復系統預設")+
          "，高德會關閉。請先停妥、結束導航，確認上方裝置正確。")
    if confirm("確認執行請輸入 YES，其他輸入取消 > ").strip() != "YES":
        print("已取消。")
        return
    if current() is not before:
        raise ValueError("裝置設定有變，請重新檢查。")
    reply = shell("am", "compat", "enable" if target else "reset", CHANGE, PACKAGE)
    if re.search(r"exception|permission denial|not allowed|error", reply, re.I) or current() is not target:
        raise ValueError("未確認變更成功。請重新執行 check 檢查，若車機不支援請用全螢幕。")
    print("已驗證設定。下次從 V9 開啟高德後，請確認定位點及地圖邊界。")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="V9 高德左框尺寸工具，預設只檢查")
    parser.add_argument("action", nargs="?", default="check", choices=("check","apply","reset"))
    parser.add_argument("--serial", help="指定已授權的 ADB 裝置")
    args = parser.parse_args()
    try:
        execute(args.action, args.serial)
    except (OSError, ValueError, subprocess.TimeoutExpired, EOFError) as error:
        print("未完成。", "請先安裝 Android Platform Tools 並確認 adb 可用。" if isinstance(error,OSError) else error)
        sys.exit(1)
