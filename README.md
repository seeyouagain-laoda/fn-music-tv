<p align="center">
  <img src="docs/assets/logo.svg" width="96" height="96" alt="回声台 Logo">
</p>

<h1 align="center">回声台 · 触屏音箱与低配终端修改版 (Touch Mod)</h1>

<p align="center">
  面向 <strong>小爱触屏音箱（X08E 等 8 英寸横屏设备）</strong>、安卓平板、车机与 Android TV 的飞牛 fnOS 音乐第三方客户端深度定制版
</p>

<p align="center">
  <a href="https://github.com/seeyouagain-laoda/fn-music-tv/releases/latest"><strong>下载最新通用 APK (Releases)</strong></a>
  ·
  <a href="#二核心技术原理深度解析">技术原理</a>
  ·
  <a href="#三小爱触屏音箱连接飞牛-nas-音乐实战教程">小爱音箱接入教程</a>
  ·
  <a href="#五从源码构建">源码构建</a>
</p>

---

> 本仓库 Fork 自开源项目 [QiaoKes/fn-music-tv](https://github.com/QiaoKes/fn-music-tv)（基于 `v1.1.2`，遵循 GPL-3.0 协议；`main` 分支保留原版基线，`touch-mod` 为本修改版默认分支）。本项目与飞牛官方及小米官方无关，所有设备接入均基于用户自有局域网硬件。

---

## 一、直接下载安装与核心改造亮点

### 1. 一键下载预编译通用 APK

前往本仓库 **[GitHub Releases 页面](https://github.com/seeyouagain-laoda/fn-music-tv/releases/latest)** 直接下载已签名的正式版通用安装包：

- **安装包文件名**：`fn-music-tv-1.1.2-touch-mod-universal.apk`
- **架构与系统兼容**：内置 `arm64-v8a`、`armeabi-v7a`（含小爱触屏音箱 Pro 8 32 位系统）、`x86`、`x86_64` 全架构原生 `libFLAC` 解码器；支持 **Android 6.0（API 23）及以上**系统，采用 `v1 + v2` 双签名，不强制要求 Android TV Leanback 特性，手机、平板、触屏音箱、车机、电视盒子均可直接安装。

### 2. 相比原版的核心升级（`touch-mod`）

- **全新翡翠绿双栏局域网登录界面**：重构原版简陋的单列高对比橙框表单，改为左侧「局域网 / HTTPS / 反代填写指南 + 触屏一键填入模板（`192.168.x:5666` / `fnOS:5667`）+ 实时目标端点预览」、右侧「带矢量图标的沉浸式毛玻璃登录卡片」，支持触屏单次点击即刻聚焦唤起键盘，同时完整保留电视遥控器四向焦点导航。
- **QQ 音乐风三段式触屏主界面**：
  - 顶部常驻胶囊导航栏（`发现曲库` / `我喜欢` / `歌手` / `专辑` / `歌单` / `搜索` / `账号` / `设置`）；
  - 首页直出完整可点播曲库列表（封面、音质角标、时长、当前播放高亮、独立红心收藏键），底部常驻全局迷你播放控制栏与 54% 宽触屏队列抽屉；
  - 全屏播放页去掉小屏上喧宾夺主的半屏唱片封面，改为**全宽大字号双语同步歌词常显布局**，配备左上角显式「返回列表」按钮、歌词行点击跳转进度、进度条横向拖动手势。
- **补齐「全库搜索」与无人值守播放自愈**：
  - 接入飞牛音乐原生 `search/{track,artist,album}` 接口，支持 380ms 防抖实时并发搜索、历史关键词胶囊与搜索结果直接构建滑动队列起播；
  - **默认随机播放且分页不退化**：修复 250 首滑动窗口翻页加载与歌曲元数据补全时的洗牌序异步竞态退化 Bug；
  - **无操作自动息屏 + 息屏后台持续播放**：支持 1 / 2 / 5 / 10 分钟无操作自动关屏（默认 5 分钟）且音乐绝不中断；
  - **播放流异常 5 秒自动跳过切歌** + **设置页「启动自动续播」开关** + **全屏隐藏控制栏左右键盲切**。
- **2GB 低内存与 eMMC 闪存专项减负**：
  - 本地 `.lrc` 歌词优先秒出（未命中再回退在线歌词源）；
  - 修复上游 `PRAGMA incremental_vacuum` 惰性游标未调用 `moveToFirst()` 导致 SQLite 数据库空闲页永不回收的缺陷，启动自动压缩数据库体积；
  - 进度快照刷盘间隔由 `5s` 拉长至 `30s` 且暂停态零写入，降低 `>90%` eMMC 闪存写放大；
  - 封面内存缓存池由 `64 MB` 收敛至 `24 MB` 并对 JPEG 封面启用 `RGB_565` 解码；`SecureTokenStore` 增加 Android 9 硬件 Keystore 异常时的软件 AES-256 密钥兜底。
- **随仓附带小爱音箱自动化接入脚本（`tools/`）**：内置零第三方依赖的 `tools/find_speaker.py`（局域网自动扫音箱无线 ADB）与 `tools/fix_echo_cert.py`（一键写 `hosts` + 导入飞牛自签 CA 证书 + 90 天换证自愈）。

### 3. 界面预览

| 全新局域网登录页（双栏触屏增强） | 首页曲库 / 歌手与播放 |
| --- | --- |
| ![全新局域网登录界面](docs/images/touch-login.png) | ![我的音乐](docs/images/me.png) |

---

## 二、核心技术原理深度解析

很多人好奇：**小爱触屏音箱既没有应用商店，小爱语音也不认识飞牛音乐，甚至飞牛 HTTPS 还是每 90 天变一次的自签证书、音箱一息屏还会自动把第三方音乐掐断——这套方案到底是怎么打通并稳定跑起来的？** 下面把四层核心原理完整拆解清楚。

### 1. 小爱触屏音箱（以 Redmi X08E 为例）的底层运行机制

Redmi 小爱触屏音箱 Pro 8（型号 `X08E`，代号 `mico_x08e`）本质上是一台运行 **Android 9（SDK 28）** 的 ARMv7/ARM64 嵌入式平板（MediaTek MT8167 四核 A35 + 2GB RAM + 8GB eMMC + 1280×800 IPS 触屏）：

- **为什么不能走语音唤醒第三方 App**：系统预装的 `com.xiaomi.micolauncher` 垄断了桌面 Launcher 与麦克风唤醒链路（云端意图识别只认内置 QQ 音乐/小爱技能），在无 Magisk / LSPosed 的 Android 9 Enforcing 环境下强行 Hook 桌面风险极高，可能导致原生语音控制智能家居失效。
- **最稳妥的正解路线（无线 ADB 侧载 + 触屏直控 + ART 机器码预编译）**：
  - 音箱开启无线 ADB（端口 `TCP 5555`）后，可直接通过局域网 `adb install` 安装第三方 APK，从桌面或快捷方式点开即用，与原生「小爱同学」语音问答、智能家居控制和平共存、互不干扰。
  - **为什么必须做 ART `speed` AOT 编译**：MT8167 单核性能较弱，Jetpack Compose 初次运行若走 JIT 解释执行，滑动列表与滚动歌词时 CPU 占用高达 `~59%`。安装后执行一次 `cmd package compile -m speed -f com.fnmusic.tv`，让系统在本地将全部字节码预编译为原生机器码，加上本修改版移除歌词 `Offscreen` 离屏渲染缓冲与二分查找行定位，稳态播放 CPU 直接降至 **`~13%`**。

### 2. 飞牛 fnOS 音乐通信原理与两种局域网连接方案（HTTP vs 自签 HTTPS）

回声台**不依赖 SMB / WebDAV 文件共享**，而是直接调用飞牛 NAS 上的「飞牛音乐（`trim.music`）」官方后端接口（监听在飞牛网关 `/music/api/v1/*` 下）：

```text
小爱音箱 / 平板 / 电视 (回声台客户端)
   ├── POST /music/api/v1/user/password-login     (SHA-256 密码摘要鉴权，不传明文密码)
   ├── GET  /music/api/v1/track/list              (拉取曲库分页、歌手、专辑、歌单)
   ├── GET  /music/api/v1/search/{track,artist,album}?q=...  (服务端实时检索)
   ├── GET  /music/api/v1/lyric/list              (读取音乐目录下同名 .lrc 或内嵌歌词)
   └── GET  /music/api/v1/track/stream?guid=...   (Media3 ExoPlayer 原码音频流直出)
```

在家庭局域网内连接飞牛 NAS 有**两条路径**，原理与适用场景截然不同：

#### 路径 A：局域网 HTTP 免证书直连（推荐新手，无需 Root、零折腾）
- **原理**：飞牛 fnOS 默认在 `5666` 端口提供 HTTP 访问（Nginx 同样挂载了 `/music/api/v1/` 路由）。本修改版 APK 在 `network_security_config.xml` 中已显式声明 `cleartextTrafficPermitted="true"`。
- **用法**：在回声台登录界面直接填 `<飞牛NAS局域网IP>:5666`（如 `192.168.1.10:5666`），**取消勾选 `HTTPS`**，填账号密码即可直连，完全不受 90 天证书轮换影响。

#### 路径 B：飞牛 `5667` 自签 HTTPS 加密连接（强制开启 HTTPS 跳转时的标准解法）
如果你在飞牛后台开启了「强制 HTTPS」或只开放了 `5667` 端口，直接填 `https://192.168.1.10:5667` 一定会报**无法连接 NAS**，原因有二：
1. **SAN 主机名校验拦截**：飞牛系统自动签发的 X.509 证书中，`Subject` 固定为 `O=fnOS, CN=fnOS`，扩展项 **`Subject Alternative Name (SAN)` 只有 `DNS:fnOS`，不包含任何局域网 IP**。根据 RFC 6125 与 Android OkHttp `OkHostnameVerifier` 规范，用 IP 访问不含该 IP SAN 的证书会直接握手失败。因此：**客户端请求地址必须写 `fnOS:5667`，同时通过设备 `/system/etc/hosts`（或局域网软路由/AdGuardHome DNS）把 `fnOS` 解析到飞牛局域网 IP**。
2. **CA 信任锚点与 90 天轮换**：自签证书不被 Android 默认根证书库信任。
   - **普通安卓手机 / 平板（无 Root）**：本修改版已在 `network_security_config.xml` 同时信任 `<certificates src="system" />` 与 `<certificates src="user" />`，只需在浏览器导出飞牛证书并在安卓「设置 -> 安全 -> 从存储设备安装 CA 证书」导入即可。
   - **小爱触屏音箱（已带 `/system/xbin/su`，但系统裁剪了证书安装界面）**：Android 系统级 CA 目录为 `/system/etc/security/cacerts/`，文件名必须严格命名为 **`<subject_hash_old>.0`**（OpenSSL 对 `O=fnOS, CN=fnOS` 的 ASN.1 DER 字节取 MD5 前 4 字节小端十六进制，恒定为 **`15d9fa7c.0`**）。另外飞牛系统每 **90 天**会自动重新生成一张新密钥的自签证书，换证后需覆盖更新 `15d9fa7c.0` 并重启音箱——本仓库提供的 `tools/fix_echo_cert.py` 正是把这整套 ASN.1 哈希计算、指纹比对、Root 挂载写入与重启拉起封装成了一条命令。

### 3. 「无操作自动息屏，但音乐持续后台播放」的三层攻防原理

把触屏音箱当床头/桌面音乐机时，既不能让屏幕 24 小时常亮烧屏刺眼，又不能一息屏就停音乐。在小爱音箱上必须同时打通三层机制：

1. **第一层（解除视图常亮锁）**：Android TV 客户端通常在播放页设置 `View.keepScreenOn = true`（持有 `SCREEN_BRIGHT_WAKE_LOCK`）。本修改版改为由「设置 -> 无操作自动息屏」接管（可选 1 / 2 / 5 / 10 分钟或常亮，**默认 5 分钟**），非「常亮」档位下播放页主动释放屏幕唤醒锁。
2. **第二层（对抗小爱桌面开机重置息屏时间）**：实测小爱音箱每次重启开机约 20 秒后，`com.xiaomi.micolauncher` 会偷偷把系统数据库 `Settings.System.screen_off_timeout` 改回 `2147483647`（约 24.8 天，即永不息屏）。修改版新增 `ScreenTimeoutController`，利用 `android.permission.WRITE_SETTINGS` 权限在回声台每次回到前台及修改设置时自动检测并把系统 `screen_off_timeout` 校准回设定毫秒数（如 `300000`）。
3. **第三层（免疫息屏瞬间的 `FakeClient` 假音频焦点抢占）**：这是最隐蔽的坑——在小爱音箱上，**无论超时自动息屏还是手动短按电源键息屏，屏幕刚进入 `SCREEN_OFF` 的同一毫秒，`micolauncher` 内部的 `FakeClient` 就会向系统 `AudioManager` 申请 `AUDIOFOCUS_GAIN` 独占焦点**。标准播放器若委托 ExoPlayer 自动处理音频焦点（`handleAudioFocus = true`），收到 `AUDIOFOCUS_LOSS` 就会立刻暂停播放。本修改版在 `PlaybackService.kt` 中：
   - 配置 `ExoPlayer.Builder.setWakeMode(C.WAKE_MODE_NETWORK)`：息屏后继续持有 CPU `PARTIAL_WAKE_LOCK` 与高性能 `WifiLock`，防止系统休眠断网；
   - 配置 `setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)`：豁免被动失焦暂停，实现自动息屏或手动按电源键关屏后音乐依然丝滑连播。

### 4. 随机播放防退化、SQLite 游标压缩与 2GB 内存治理原理

- **250 首滑动队列随机模式不退化**：当曲库超过 250 首时，客户端采用 `SlidingQueueState` 滑动分页窗口按需预取前后页。原版在滑动窗口增删页或补全单曲元数据时，若恰好与异步 `SetShuffleOrder` 命令的 `snapshotRevision` 递增撞车，就会误判校验失败并回退成 `ListRepeat`（列表循环）写死到数据库。修改版拆分为独立的 `nextShuffleActivationId` 激活流水号并引入 `desiredPlayMode` 自愈重试，彻底根治「听着听着随机播放变顺序播放」的顽疾。
- **修复 Android `SQLiteCursor` 惰性求值导致数据库膨胀**：Android Room/Framework 中执行 `db.query("PRAGMA incremental_vacuum(1024)").close()` 时，由于 `SQLiteQuery` 在首次调用 `Cursor.moveToFirst()` 之前根本不会调用底层 `sqlite3_step()`，导致空闲页回收实际上从未执行，长期运行后数据库文件里近 90% 都是空白 `freelist` 页。修改版改为 `.use { it.moveToFirst() }` 并在启动 `onOpen` 时自动检测回收，配合 `30s` 按需快照（暂停不写库），实测数据库磁盘占用直接下降 `76%+`。
- **2GB RAM 封面内存池减半**：将解码位图 LRU（`16 MB`）与压缩字节缓存（`8 MB`）总上限从 `64 MB` 收敛至 `24 MB`，并对不含透明通道的 `image/jpeg` 封面采用 `Bitmap.Config.RGB_565`（每像素 2 字节替代 `ARGB_8888` 的 4 字节），像素内存直接减半。

---

## 三、小爱触屏音箱连接飞牛 NAS 音乐实战教程

### 0. 前置条件

1. **飞牛 NAS 端**：已在飞牛应用中心安装并启用「飞牛音乐」，建立媒体库并扫描出音乐文件。
   - *建议*：在路由器 DHCP 后台给**飞牛 NAS** 和**小爱音箱**都做一条 **IP 静态绑定**，一劳永逸避免局域网 IP 漂移。
2. **小爱触屏音箱端**：已开启无线 ADB（`TCP 5555` 端口开放；X08E 等机型开启无线 ADB / Root 的硬件教程可参考社区对应固件开启指南）。
3. **电脑端**：已安装 `adb`（[Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)）与 Python 3（仅在使用自动化辅助脚本时需要，无需 `pip install` 任何第三方库）。

---

### 第一步：自动找到音箱 IP 并连接无线 ADB

如果你不知道音箱当前的局域网 IP，直接运行仓库自带的扫描工具：

```bash
python tools/find_speaker.py --connect
```

或者已知音箱 IP（下文以 `<SPEAKER_IP>` 代指，例如 `192.168.1.40`），直接手动连接：

```bash
adb connect <SPEAKER_IP>:5555
adb devices
```

---

### 第二步：下载并安装回声台 APK + 开启息屏与性能加速

1. 从 [Releases](https://github.com/seeyouagain-laoda/fn-music-tv/releases/latest) 下载 `fn-music-tv-1.1.2-touch-mod-universal.apk`。
   > **注意**：如果你之前装过原版或其他签名的 `com.fnmusic.tv`，首次切换签名请先执行一次 `adb -s <SPEAKER_IP>:5555 uninstall com.fnmusic.tv`。
2. 执行安装与三项推荐系统调优命令：

```bash
# 1. 安装通用正式版 APK
adb -s <SPEAKER_IP>:5555 install -r fn-music-tv-1.1.2-touch-mod-universal.apk

# 2. 授予修改系统设置权限（使「5 分钟无操作自动息屏」能自动覆盖小爱桌面的永不息屏重置）
adb -s <SPEAKER_IP>:5555 shell appops set com.fnmusic.tv WRITE_SETTINGS allow

# 3. 执行 ART speed 全量机器码预编译（强烈建议！MT8167 芯片 CPU 占用可从 ~59% 降至 ~13%）
adb -s <SPEAKER_IP>:5555 shell cmd package compile -m speed -f com.fnmusic.tv

# 4. 加入 Android Doze 电池优化白名单，防止长时间息屏后系统断网杀后台
adb -s <SPEAKER_IP>:5555 shell dumpsys deviceidle whitelist +com.fnmusic.tv
```

---

### 第三步：按你的飞牛网络模式选择连接配置（二选一）

#### 方式一：局域网 HTTP 免证书直连（最省心，无需 Root）

只要你的飞牛 NAS 没有关闭 HTTP 端口（默认 `5666`），**无需在音箱上做任何证书或 hosts 操作**，直接跳到第四步登录即可！

#### 方式二：飞牛 `5667` 自签 HTTPS 加密直连（已 Root 音箱一键配置）

如果飞牛开启了强制 HTTPS（默认端口 `5667`），使用仓库内置脚本**一条命令**完成 `hosts` 写入、飞牛实时证书提取、`15d9fa7c.0` 系统 CA 安装与重启生效（下文 `<NAS_IP>` 替换为你的飞牛局域网 IP，如 `192.168.1.10`）：

```bash
python tools/fix_echo_cert.py --nas-host <NAS_IP> --speaker-ip <SPEAKER_IP> --setup-hosts
```

<details>
<summary>展开查看：不借助 Python 脚本的纯手工 ADB 命令等价流程</summary>

```bash
# 1. 导出飞牛 5667 端口自签证书并计算系统 CA 文件名（15d9fa7c.0）
echo | openssl s_client -connect <NAS_IP>:5667 -servername fnOS 2>/dev/null | openssl x509 -outform PEM > 15d9fa7c.0

# 2. 推送至音箱临时目录
adb -s <SPEAKER_IP>:5555 push 15d9fa7c.0 /data/local/tmp/15d9fa7c.0

# 3. 通过原厂 su 0 挂载根目录可写，写入 hosts 与系统 CA 证书（注意小爱原厂 su 语法为 `su 0 <命令>`，不是 `su -c`）
adb -s <SPEAKER_IP>:5555 shell "su 0 mount -o rw,remount /"
adb -s <SPEAKER_IP>:5555 shell "su 0 sh -c 'grep -q \" fnOS$\" /system/etc/hosts || echo \"<NAS_IP> fnOS\" >> /system/etc/hosts'"
adb -s <SPEAKER_IP>:5555 shell "su 0 cp /data/local/tmp/15d9fa7c.0 /system/etc/security/cacerts/15d9fa7c.0"
adb -s <SPEAKER_IP>:5555 shell "su 0 chmod 644 /system/etc/security/cacerts/15d9fa7c.0"
adb -s <SPEAKER_IP>:5555 shell "su 0 chown root:root /system/etc/security/cacerts/15d9fa7c.0"
adb -s <SPEAKER_IP>:5555 shell "su 0 mount -o ro,remount /"

# 4. 重启音箱使系统信任库加载新 CA
adb -s <SPEAKER_IP>:5555 shell "su 0 reboot"
```
</details>

---

### 第四步：在全新登录界面填入连接信息

通过命令直接拉起回声台（或在音箱第三方桌面中点击「回声台」图标）：

```bash
adb -s <SPEAKER_IP>:5555 shell monkey -p com.fnmusic.tv -c android.intent.category.LAUNCHER 1
```

在新版双栏登录界面中按对应方式填写（左侧也提供了触屏一键快捷模板按钮）：

| 连接场景 | 「NAS 地址或 FNID」填什么 | 「HTTPS」开关 | 账号 / 密码 | 安全码（可选） |
| --- | --- | --- | --- | --- |
| **局域网 HTTP 免证书（推荐）** | `<NAS_IP>:5666`（例：`192.168.1.10:5666`） | **不勾选** | 飞牛用户名与密码 | 未开外网访问码留空 |
| **飞牛自签 HTTPS（已跑第三步脚本）** | **`fnOS:5667`**（注意必须是 `fnOS`，不能填 IP） | **勾选** | 飞牛用户名与密码 | 开启了安全码则填写 |
| **自有域名 / 公网反代 HTTPS** | `music.example.com` 或 `nas.example.com:8443` | **勾选** | 飞牛用户名与密码 | 开启了安全码则填写 |

> **中文用户名输入小贴士**：若音箱自带输入法不便输入中文账号，可首次用手机/电脑 ADB 辅助，或先在飞牛后台给音箱建一个纯英文账号并授权音乐库只读权限。

---

### 第五步：进阶技巧（本地双语歌词秒出 & 90 天证书自动续期）

#### 1. 让每首歌 100% 秒出本地精准歌词
飞牛音乐自带的云端元数据刮削容易受接口限制失败。最稳的做法是在飞牛 NAS 的音乐文件夹里为音频文件放置**完全同名的 `.lrc` 文件**：

```text
/你的飞牛音乐目录/
├── 周杰伦 - 晴天.mp3
├── 周杰伦 - 晴天.lrc      <-- 文件名与音频完全一致（仅扩展名改为 .lrc）
```

本修改版已将歌词优先级调整为**「飞牛本地 `.lrc` 优先 -> 未命中时自动并发检索 QQ / 酷狗 / 网易云在线双语逐字歌词」**，本地有 `.lrc` 时切歌毫秒级加载，双语时间戳自动上下同行展示。

#### 2. 飞牛 90 天自签证书轮换无人值守自愈（仅「方式二 自签 HTTPS」需要）
如果你走的是 `fnOS:5667` 自签 HTTPS，每过约 90 天飞牛自动换证后，音箱会提示「无法连接 NAS」。除了在电脑上手动跑一次 `python tools/fix_echo_cert.py --nas-host <NAS_IP> --speaker-ip <SPEAKER_IP>` 外，**飞牛 NAS 本身其实可直接安装 `adb`（`sudo apt install -y adb`）并在 NAS 上部署 `systemd` 每周定时巡检**，彻底脱离电脑 7×24 小时自愈：

```ini
# /etc/systemd/system/echo-cert-guard.service
[Unit]
Description=FnMusicTV fnOS TLS Certificate Self-Healing Guard
After=network-online.target

[Service]
Type=oneshot
Environment=HOME=/root
ExecStart=/usr/bin/python3 /usr/local/bin/fix_echo_cert.py --nas-host 127.0.0.1 --speaker-ip <SPEAKER_IP>
```

```ini
# /etc/systemd/system/echo-cert-guard.timer
[Unit]
Description=Weekly FnMusicTV Certificate Check

[Timer]
OnBootSec=15min
OnCalendar=Mon *-*-* 10:00:00
Persistent=true

[Install]
WantedBy=timers.target
```

启用定时器：`sudo systemctl daemon-reload && sudo systemctl enable --now echo-cert-guard.timer`（首次运行前请确保音箱已允许 NAS 的 ADB 公钥，或音箱 `ro.adb.secure` 为免确认状态）。

---

## 四、触屏与遥控器操作速查

| 操作方式 | 支持手势 / 按键说明 |
| --- | --- |
| **触屏操作（小爱音箱 / 平板 / 车机）** | 顶部胶囊一键切换 `发现曲库 / 我喜欢 / 歌手 / 专辑 / 歌单 / 搜索 / 设置`；底部常驻播放条左侧点击展开全屏大字歌词，右侧直接点红心、切换随机/循环/单曲、切歌与呼出队列抽屉；全屏歌词页支持**点击任意歌词行跳转进度**、**横向拖动进度条**与左上角「返回列表」。 |
| **电视遥控器（Android TV / 盒子）** | 四向方向键移动焦点，确认键播放/选中；全屏播放页隐藏控制栏时，按**左 / 右方向键或媒体键直接盲切上一首 / 下一首**，按确认键暂停/继续，按返回键返回上一级（首页双击返回退出）。 |

---

## 五、从源码构建

环境要求：

- **JDK 21**（必须为 Java 21）
- **Android SDK 36** & Build-Tools `36.0.0`

### 1. 构建侧载调试包（包名 `com.fnmusic.tv.debug`，适合二次开发调试）

```sh
git clone -b touch-mod https://github.com/seeyouagain-laoda/fn-music-tv.git
cd fn-music-tv
./gradlew :app:assembleSideloadDebug
```

产物路径：`app/build/outputs/apk/sideload/debug/fn-music-tv-1.1.2-sideload-debug.apk`

### 2. 构建独立签名的通用正式包（包名 `com.fnmusic.tv`，开启 R8 压缩优化）

准备自己的签名密钥库（例如存放在 `~/.config/fn-music-tv/release.jks`，别名 `fn-music-tv`，密码写入 `~/.config/fn-music-tv/release.password`），执行：

```sh
./gradlew \
  -PallowWithoutFnConnect=true \
  -PallowWithoutUpdateManifest=true \
  :app:assembleSideloadRelease
```

产物路径：`app/build/outputs/apk/sideload/release/fn-music-tv-1.1.2-sideload-release.apk`

### 3. 运行单元测试

```sh
./gradlew \
  :core:model:test \
  :core:data:testDebugUnitTest \
  :core:playback:testDebugUnitTest \
  :app:testSideloadDebugUnitTest
```

---

## 六、项目结构

```text
app/              Compose 触屏/TV 双栖界面（含全新双栏登录页、全库搜索页、大字歌词页）与应用容器
core/model/       曲库、滑动队列、播放模式（默认 Shuffle）与偏好设置领域模型
core/data/        飞牛音乐 REST API、会话加密存储（含 Android 9 软件密钥兜底）、Room 缓存与自动压缩
core/lyrics/      多源在线双语逐字歌词检索、评分与解析模块
core/playback/    Media3 ExoPlayer 后台播放服务（网络唤醒锁 + 焦点防抢占）与滑动队列控制器
tools/            小爱触屏音箱无线 ADB 自动发现（find_speaker.py）与飞牛证书自愈工具（fix_echo_cert.py）
```

---

## 七、致谢与开源许可

- 上游原版项目：[QiaoKes/fn-music-tv](https://github.com/QiaoKes/fn-music-tv)（作者 Tag mig hånden），提供了扎实的 Kotlin + Compose + Media3 基础架构。
- 社区参考：全库搜索 API 映射与异常自动跳过思路参考了 `xxNull-lsk/fn-music-tv` 社区 PR，启动自动续播参考了车载场景需求。
- 歌词引擎感谢 [Accompanist Lyrics Core](https://github.com/6xingyv/Accompanist-Lyrics)、[Accompanist Lyrics UI](https://github.com/6xingyv/Accompanist) 与 [LDDC](https://github.com/chenmozhijin/LDDC)。
- **开源许可**：本项目遵循 [GNU General Public License v3.0](LICENSE) 协议开源。任何基于本项目的修改与再分发版本同样须以 GPL-3.0 协议开放完整源代码。
