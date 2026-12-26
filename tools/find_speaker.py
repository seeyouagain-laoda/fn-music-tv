#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
小爱触屏音箱（X08E / mico_x08e）局域网无线 ADB 自动发现工具

原理：
  并发扫描当前局域网 /24 网段的 TCP 5555 端口，对开放端口执行 `adb connect`
  并读取 `ro.product.model` / `ro.product.device`，自动识别小爱触屏音箱 Pro 8（X08E）或其他安卓设备。

用法：
  python tools/find_speaker.py                          # 自动探测本机所在 /24 网段并列出所有 ADB 设备
  python tools/find_speaker.py --subnet 192.168.1       # 指定扫描 192.168.1.1~254
  python tools/find_speaker.py --connect                # 找到音箱后保持 adb connect 连接状态
"""
import argparse
import concurrent.futures as cf
import os
import shutil
import socket
import subprocess
import sys

TARGET_MODELS = {"X08E", "LX04", "X08A", "X08C", "X10A"}
TARGET_DEVICES = {"mico_x08e", "mico_lx04", "mico_x08a", "mico_x08c", "mico_x10a"}


def detect_default_subnet():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("223.5.5.5", 53))
        local_ip = s.getsockname()[0]
        parts = local_ip.split(".")
        if len(parts) == 4:
            return ".".join(parts[:3])
    except Exception:
        pass
    finally:
        s.close()
    return "192.168.1"


def resolve_adb(custom_adb=""):
    candidates = [
        custom_adb,
        os.environ.get("ADB_BIN", ""),
        shutil.which("adb") or "",
    ]
    android_home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    if android_home:
        exe = "adb.exe" if os.name == "nt" else "adb"
        candidates.append(os.path.join(android_home, "platform-tools", exe))
    for path in candidates:
        if path and os.path.isfile(path):
            return path
    raise FileNotFoundError("未找到 adb 可执行文件，请先安装 Android SDK Platform-Tools 并加入 PATH，或设置 ADB_BIN 环境变量。")


def port_open(ip, port=5555, timeout=0.35):
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.settimeout(timeout)
    try:
        return s.connect_ex((ip, port)) == 0
    except Exception:
        return False
    finally:
        s.close()


def run_adb(adb_bin, *args, timeout=20):
    env = dict(os.environ)
    env["MSYS_NO_PATHCONV"] = "1"
    p = subprocess.run(
        [adb_bin] + list(args),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        env=env,
        timeout=timeout,
    )
    return (p.stdout or "") + (p.stderr or "")


def identify(adb_bin, ip):
    dev = f"{ip}:5555"
    run_adb(adb_bin, "connect", dev, timeout=12)
    out = run_adb(
        adb_bin,
        "-s",
        dev,
        "shell",
        "getprop ro.product.model; getprop ro.product.device; getprop ro.build.version.release",
        timeout=15,
    )
    lines = [
        x.strip()
        for x in out.splitlines()
        if x.strip() and "connected" not in x.lower() and "daemon" not in x.lower()
    ]
    if len(lines) < 2:
        return None
    model = lines[0]
    device = lines[1]
    android_ver = lines[2] if len(lines) > 2 else "?"
    run_adb(adb_bin, "disconnect", dev, timeout=8)
    return (ip, model, device, android_ver)


def main():
    parser = argparse.ArgumentParser(description="局域网小爱触屏音箱无线 ADB 自动发现工具")
    parser.add_argument("--subnet", default=detect_default_subnet(), help="局域网前三段，例如 192.168.1")
    parser.add_argument("--adb", default="", help="指定 adb 可执行文件路径")
    parser.add_argument("--connect", action="store_true", help="发现目标音箱后自动保持 adb connect")
    args = parser.parse_args()

    adb_bin = resolve_adb(args.adb)
    print(f"[*] 使用 ADB : {adb_bin}")
    print(f"[*] 正在扫描 : {args.subnet}.1 ~ {args.subnet}.254 (TCP 5555) ...")

    ips = [f"{args.subnet}.{i}" for i in range(1, 255)]
    live = []
    with cf.ThreadPoolExecutor(max_workers=128) as ex:
        for ip, ok in zip(ips, ex.map(port_open, ips)):
            if ok:
                live.append(ip)

    print(f"[*] 发现开放 5555 端口设备 {len(live)} 台: {', '.join(live) if live else '(无)'}")
    if not live:
        print("[!] 未发现开放无线 ADB 的设备，请确认音箱已刷入/开启无线 ADB 且与当前电脑处于同一局域网。")
        return 1

    found = []
    with cf.ThreadPoolExecutor(max_workers=8) as ex:
        for item in ex.map(lambda ip: identify(adb_bin, ip), live):
            if item:
                found.append(item)

    speaker_ip = None
    print("\n%-16s %-14s %-16s %-10s %s" % ("IP 地址", "型号", "设备代号", "Android", "识别结果"))
    print("-" * 68)
    for ip, model, device, ver in found:
        is_speaker = model in TARGET_MODELS or device in TARGET_DEVICES or "mico" in device.lower()
        tag = "<== 小爱触屏音箱" if is_speaker else ""
        if is_speaker and speaker_ip is None:
            speaker_ip = ip
        print("%-16s %-14s %-16s %-10s %s" % (ip, model, device, ver, tag))

    if not speaker_ip:
        print("\n[!] 未识别到小爱触屏音箱，请核对上方列表中的型号。")
        return 2

    print(f"\n[+] 目标音箱地址: {speaker_ip}:5555")
    if args.connect:
        print(run_adb(adb_bin, "connect", f"{speaker_ip}:5555", timeout=15).strip())
    return 0


if __name__ == "__main__":
    sys.exit(main())
