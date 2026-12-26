#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
回声台 × 飞牛 fnOS 自签 HTTPS 证书一键导入与 90 天轮换自愈工具（纯 Python 标准库，零 openssl 依赖）

背景原理：
  1. 飞牛 fnOS 默认 HTTPS 端口（5667）使用的是飞牛系统自动生成的自签名证书，
     其 SAN（Subject Alternative Name）仅包含 `DNS:fnOS`，不包含局域网 IP；
     因此客户端使用 HTTPS 直连时，登录地址必须填写 `fnOS:5667`，并在音箱 `/system/etc/hosts` 映射 `<NAS_IP> fnOS`。
  2. 飞牛自签证书约每 90 天自动续期轮换一次。换证后设备内的旧 CA 失效，会导致 TLS 握手报错「无法连接 NAS」。
  3. 本脚本直连飞牛 NAS 5667 端口（SNI=fnOS）提取实时证书，用纯 Python 计算 Android 系统信任库所需的
     `<subject_hash_old>.0`（固定为 `15d9fa7c.0`）及 SHA-256 指纹，与音箱 `/system/etc/security/cacerts/` 比对；
     不一致时自动通过 root（支持 `su 0 <cmd>` 与 `adb root`）写入 hosts 与新证书、重启音箱并自动拉起回声台。

用法：
  # 首次接入：写入 hosts 映射 + 导入飞牛自签 CA 证书 + 重启生效
  python tools/fix_echo_cert.py --nas-host <NAS局域网IP> --speaker-ip <音箱局域网IP> --setup-hosts

  # 日常巡检 / 90 天证书轮换自愈（可放入 NAS systemd timer 或计划任务每周自动跑）
  python tools/fix_echo_cert.py --nas-host <NAS局域网IP> --speaker-ip <音箱局域网IP>

  # 仅检查证书指纹是否一致（一致返回 0，不一致返回 1）
  python tools/fix_echo_cert.py --nas-host <NAS局域网IP> --speaker-ip <音箱局域网IP> --check
"""
import argparse
import base64
import hashlib
import os
import shutil
import socket
import ssl
import struct
import subprocess
import sys
import tempfile
import time

SNI = "fnOS"
CACERT_DIR = "/system/etc/security/cacerts"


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
    raise FileNotFoundError("未找到 adb 可执行文件，请安装 Android SDK Platform-Tools 或通过 --adb 指定路径。")


def sh(args, timeout=90):
    env = dict(os.environ)
    env["MSYS_NO_PATHCONV"] = "1"
    p = subprocess.run(
        args,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        env=env,
        timeout=timeout,
    )
    return p.returncode, (p.stdout or "") + (p.stderr or "")


def format_sha256_fp(der_bytes):
    digest = hashlib.sha256(der_bytes).hexdigest().upper()
    return ":".join(digest[i : i + 2] for i in range(0, len(digest), 2))


def der_to_pem(der_bytes):
    b64 = base64.b64encode(der_bytes).decode("ascii")
    lines = [b64[i : i + 64] for i in range(0, len(b64), 64)]
    return "-----BEGIN CERTIFICATE-----\n" + "\n".join(lines) + "\n-----END CERTIFICATE-----\n"


def _asn1_read_tlv(buf, offset):
    tag = buf[offset]
    offset += 1
    first_len = buf[offset]
    offset += 1
    if first_len & 0x80 == 0:
        length = first_len
    else:
        num_bytes = first_len & 0x7F
        length = int.from_bytes(buf[offset : offset + num_bytes], "big")
        offset += num_bytes
    return tag, offset, offset + length


def subject_hash_old_from_der(der_bytes):
    """纯 Python 解析 X.509 TBSCertificate.subject DER 字节并计算 OpenSSL 兼容的 8 位十六进制 subject_hash_old。"""
    _, cert_val, _ = _asn1_read_tlv(der_bytes, 0)
    _, tbs_val, _ = _asn1_read_tlv(der_bytes, cert_val)
    pos = tbs_val
    tag, _, end = _asn1_read_tlv(der_bytes, pos)
    if tag == 0xA0:  # Explicit [0] version
        pos = end
    for _ in range(4):  # serialNumber, signature, issuer, validity
        _, _, pos = _asn1_read_tlv(der_bytes, pos)
    subj_start = pos
    _, _, subj_end = _asn1_read_tlv(der_bytes, pos)
    subject_der = der_bytes[subj_start:subj_end]
    md5_prefix = hashlib.md5(subject_der).digest()[:4]
    return "%08x" % struct.unpack("<I", md5_prefix)[0]


def fetch_nas_cert(nas_host, nas_port):
    ctx = ssl.create_default_context()
    ctx.check_hostname = False
    ctx.verify_mode = ssl.CERT_NONE
    with socket.create_connection((nas_host, nas_port), timeout=10) as sk:
        with ctx.wrap_socket(sk, server_hostname=SNI) as ss:
            der = ss.getpeercert(binary_form=True)
    return format_sha256_fp(der), subject_hash_old_from_der(der), der_to_pem(der)


def ensure_device(adb_bin, speaker_ip):
    target = speaker_ip if ":" in speaker_ip else f"{speaker_ip}:5555"
    for _ in range(3):
        sh([adb_bin, "connect", target], timeout=15)
        time.sleep(1.2)
        _, devs = sh([adb_bin, "devices"], timeout=15)
        for line in devs.splitlines():
            parts = line.split()
            if len(parts) >= 2 and parts[0] == target and parts[1] == "device":
                return target
    return None


def root_shell(adb_bin, dev, command, timeout=30):
    """兼容小爱音箱原厂 `/system/xbin/su`（语法 `su 0 sh -c ...`）与已经是 root 的 adbd。"""
    _, uid_out = sh([adb_bin, "-s", dev, "shell", "id -u"], timeout=15)
    if uid_out.strip().splitlines()[:1] == ["0"]:
        return sh([adb_bin, "-s", dev, "shell", command], timeout=timeout)
    escaped = command.replace("'", "'\\''")
    return sh([adb_bin, "-s", dev, "shell", f"su 0 sh -c '{escaped}'"], timeout=timeout)


def read_device_fingerprint(adb_bin, dev, hash_old):
    remote = f"{CACERT_DIR}/{hash_old}.0"
    _, out = sh([adb_bin, "-s", dev, "shell", f"cat {remote} 2>/dev/null"], timeout=20)
    if "BEGIN CERTIFICATE" not in out:
        return None
    start = out.index("-----BEGIN CERTIFICATE-----")
    end = out.index("-----END CERTIFICATE-----") + len("-----END CERTIFICATE-----")
    try:
        der = ssl.PEM_cert_to_DER_cert(out[start:end] + "\n")
        return format_sha256_fp(der)
    except Exception:
        return None


def ensure_hosts_mapping(adb_bin, dev, nas_ip):
    _, hosts_txt = sh([adb_bin, "-s", dev, "shell", "cat /system/etc/hosts"], timeout=15)
    expected = f"{nas_ip} {SNI}"
    active_lines = [
        ln.strip()
        for ln in hosts_txt.splitlines()
        if ln.strip() and not ln.strip().startswith("#")
    ]
    if any(ln.split() == [nas_ip, SNI] for ln in active_lines):
        print(f"  -> /system/etc/hosts 已存在 `{expected}`")
        return False
    print(f"  -> 写入 `/system/etc/hosts`: {expected}")
    cmd = (
        "mount -o rw,remount / ; "
        "mount -o rw,remount /system 2>/dev/null || true ; "
        f"sed -i '/[[:space:]]{SNI}$/d' /system/etc/hosts ; "
        f"echo '{expected}' >> /system/etc/hosts ; "
        "chmod 644 /system/etc/hosts ; "
        "mount -o ro,remount / 2>/dev/null || true"
    )
    root_shell(adb_bin, dev, cmd, timeout=30)
    return True


def install_cert(adb_bin, dev, pem_text, hash_old):
    with tempfile.NamedTemporaryFile("w", encoding="utf-8", suffix=".0", delete=False) as tf:
        tf.write(pem_text)
        local_pem = tf.name
    try:
        tmp_remote = f"/data/local/tmp/_fnos_{hash_old}.0"
        dst_remote = f"{CACERT_DIR}/{hash_old}.0"
        bak_remote = f"/data/local/tmp/cacert_backup_{hash_old}.0"
        rc, out = sh([adb_bin, "-s", dev, "push", local_pem, tmp_remote], timeout=60)
        if rc != 0:
            raise RuntimeError(f"adb push 失败: {out}")
        cmd = (
            "mount -o rw,remount / ; "
            "mount -o rw,remount /system 2>/dev/null || true ; "
            f"cp {dst_remote} {bak_remote} 2>/dev/null || true ; "
            f"cp {tmp_remote} {dst_remote} && "
            f"chmod 644 {dst_remote} && "
            f"chown root:root {dst_remote} && "
            f"rm -f {tmp_remote} ; "
            "mount -o ro,remount / 2>/dev/null || true"
        )
        root_shell(adb_bin, dev, cmd, timeout=40)
    finally:
        if os.path.exists(local_pem):
            os.remove(local_pem)


def reboot_and_wait(adb_bin, dev):
    print("  -> 正在重启设备以重新加载 Android 系统 CA 信任库（约需 75~110 秒）...")
    root_shell(adb_bin, dev, "reboot", timeout=15)
    time.sleep(70)
    for _ in range(45):
        sh([adb_bin, "connect", dev], timeout=12)
        _, bc = sh([adb_bin, "-s", dev, "shell", "getprop sys.boot_completed"], timeout=15)
        lines = [ln.strip() for ln in bc.splitlines() if ln.strip()]
        if lines and lines[-1] == "1":
            return True
        time.sleep(5)
    return False


def main():
    parser = argparse.ArgumentParser(description="回声台飞牛 fnOS 自签 HTTPS 证书导入与自愈工具")
    parser.add_argument("--nas-host", default=os.environ.get("ECHO_NAS_HOST", ""), required=False, help="飞牛 NAS 局域网 IP（必填）")
    parser.add_argument("--nas-port", type=int, default=int(os.environ.get("ECHO_NAS_PORT", "5667")), help="飞牛 HTTPS 端口，默认 5667")
    parser.add_argument("--speaker-ip", default=os.environ.get("ECHO_SPEAKER_IP", ""), required=False, help="音箱 IP（必填，默认端口 5555）")
    parser.add_argument("--package", default="com.fnmusic.tv", help="回声台包名，正式版为 com.fnmusic.tv，调试版为 com.fnmusic.tv.debug")
    parser.add_argument("--adb", default="", help="指定 adb 可执行文件路径")
    parser.add_argument("--setup-hosts", action="store_true", help="同时检查并写入 /system/etc/hosts 中的 `<NAS_IP> fnOS` 映射")
    parser.add_argument("--check", action="store_true", help="仅检查指纹是否一致，不写入也不重启")
    parser.add_argument("--force", action="store_true", help="强制重新写入证书并重启设备")
    args = parser.parse_args()

    if not args.nas_host or not args.speaker_ip:
        parser.error("请提供 --nas-host <飞牛NAS局域网IP> 与 --speaker-ip <音箱局域网IP>")

    adb_bin = resolve_adb(args.adb)

    print(f"[1/4] 读取飞牛 NAS ({args.nas_host}:{args.nas_port}, SNI={SNI}) 实时 TLS 证书")
    fp_nas, hash_old, pem_text = fetch_nas_cert(args.nas_host, args.nas_port)
    print(f"  NAS SHA-256 : {fp_nas}")
    print(f"  CA 文件名   : {hash_old}.0")

    print(f"[2/4] 连接设备 {args.speaker_ip}")
    dev = ensure_device(adb_bin, args.speaker_ip)
    if not dev:
        print("  [!] 无法连接设备，请检查 IP 与无线 ADB 状态（可先运行 python tools/find_speaker.py）")
        return 2

    if args.setup_hosts and not args.check:
        ensure_hosts_mapping(adb_bin, dev, args.nas_host)

    print("[3/4] 读取设备已安装的系统 CA 证书")
    fp_dev = read_device_fingerprint(adb_bin, dev, hash_old)
    print(f"  设备 SHA-256: {fp_dev or '(尚未安装)'}")

    if fp_dev == fp_nas and not args.force:
        print("[4/4] 证书指纹一致，无需更新。")
        return 0

    if args.check:
        print("[4/4] 证书不一致（--check 模式未做修改）。")
        return 1

    print("[4/4] 写入新证书并重启生效")
    install_cert(adb_bin, dev, pem_text, hash_old)
    if not reboot_and_wait(adb_bin, dev):
        print("  [!] 等待设备开机回连超时，请稍后手动检查。")
        return 3

    sh([adb_bin, "-s", dev, "shell", f"monkey -p {args.package} -c android.intent.category.LAUNCHER 1"], timeout=25)
    time.sleep(5)
    fp_after = read_device_fingerprint(adb_bin, dev, hash_old)
    print(f"  重启后复核  : {fp_after}")
    return 0 if fp_after == fp_nas else 3


if __name__ == "__main__":
    sys.exit(main())
