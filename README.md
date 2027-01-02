# FreeClip 助手 · 小爱同学

戴上 HUAWEI FreeClip，手机息屏后喊“小爱同学”，听到提示音再说指令。默认由手机听唤醒词，唤醒后切换到耳机麦克风，待机时给第二台设备留出耳机通话通道。

[下载 FreeClip 0.11.5](https://github.com/Pb-ctrl/DefaultAppPlus/releases/download/v0.5.22/FreeClip-0.11.5.apk) · [下载默认应用增强 0.5.22](https://github.com/Pb-ctrl/DefaultAppPlus/releases/download/v0.5.22/DefaultAppPlus-0.5.22.apk) · [四件套与校验值](https://github.com/Pb-ctrl/DefaultAppPlus/releases/tag/v0.5.22)

> 适用于 **ARM64 小米 / REDMI 手机、Android 13 及以上、HyperOS、可用的超级小爱和 LSPosed**。在 REDMI K80 与 HUAWEI FreeClip 上测试。其他系统版本、耳机固件和小爱版本可能有差异。非小米或华为官方产品。

## 下载与安装

上方提供已签名的安装文件，无需电脑、ADB 或编译。GitHub 自动提供的 Source code 不包含 APK。

| 文件 | 用途 |
| --- | --- |
| `FreeClip-0.11.5.apk` | 耳机佩戴检测、本地唤醒、语音输入、手势、文字回答补播和日志 |
| `DefaultAppPlus-0.5.22.apk` | 配套的默认应用增强，负责小爱音乐控制、临时暂停和播放状态回传 |
| `README.md`、`SHA256SUMS.txt` | 离线安装指南和逐文件校验值 |

1. **安装前**，确认手机自带的小爱能正常回答，已安装可用的 LSPosed。连接耳机，保留蓝牙名称 `HUAWEI FreeClip`，避免同时配对多副同名耳机。记下原有双击设置，助手会写入耳机手势，另一台设备也可能受到影响。
2. 依次安装两个 APK。已有同签名版本可覆盖升级，签名冲突时先保留原应用并记录配置，卸载会清除本地数据。默认应用增强为调试签名测试版。
3. **在 LSPosed 中分别启用两个模块**，两个模块的作用域都选「超级小爱 / 小爱同学」`com.miui.voiceassist`。本指南的功能无需勾选系统框架或所有应用。设置后重启手机。
4. 打开「FreeClip 小爱助手」，点击「开启自动监听」，按提示授权附近设备、麦克风和通知。若系统限制后台运行，在应用设置中允许自启动并检查省电限制。重启后如果没有监听通知，请重新打开助手启动监听。
5. 戴上至少一只耳机，等助手显示已佩戴。保持默认模式，手机放在能听到你说话的位置，息屏后喊“小爱同学”，听到提示后问“现在几点”。开启「文字回答未播报时，耳机自动补播」可使用手机的中文语音合成服务。

## 选择唤醒方式

| 模式 | 适合的场景 |
| --- | --- |
| 双设备友好（默认） | 手机听唤醒词，耳机接收后续指令，适合同时连接电脑和手机 |
| 仅双击 | 待机不录音，亮屏或息屏时通过双击唤醒 |
| 耳机直听 | 待机占用耳机通话通道，可能影响双设备切换和音质。播放媒体时切回手机收音 |

关键词唤醒仅在息屏并确认佩戴时工作。双耳默认左耳双击唤醒、右耳播放或暂停，单耳模式支持双击唤醒。可在「双耳手势」中调整。部分环境下双击后耳机通话通道可能建立超时，建议先测试关键词唤醒。

## 配置音乐联动

基础语音问答无需另装播放器。完整音乐联动使用已验证的 **KA Music Build 8 测试版**（包名 `com.hoilai.mm.music.autotest`）。压缩包不含播放器、音乐资源、小爱或 LSPosed。其他播放器的普通媒体控制能力取决于其媒体会话，不能保证支持相同的自动暂停和恢复。

1. 在「默认应用增强」中开启「小爱语音联动」，进入「音乐」，添加播放器并设为首选。
2. 开启音乐类别语音规则、普通听歌和播放控制。如果接受锁屏语音控制，再开启「锁屏时允许控制音乐会话」。
3. 先在播放器里正常播放一首歌，建立播放队列。戴耳机息屏测试以下三种操作。

| 唤醒后说 | 预期行为 |
| --- | --- |
| 暂停音乐 | 检测到唤醒词就临时暂停，识别指令后保持暂停 |
| 播放音乐 | 等待蓝牙媒体输出稳定，确认播放器开始播放后，助手显示「音乐已播放」 |
| 现在几点 | 唤醒前正在播放的 KA Music 暂停，回答结束且耳机仍可用时恢复原会话 |

如果没有恢复，请检查佩戴、蓝牙输出、通话状态和播放器队列。切歌的播放回执只说明播放器处于播放状态，不能单独证明曲目已切换。

## 排查与隐私

- **没有唤醒**：检查佩戴状态、耳机名称、监听通知和模式。亮屏会暂停关键词检测。默认模式需要手机能听到唤醒词。
- **没有声音**：检查 LSPosed 作用域、耳机通话和媒体音频开关，以及第二台设备是否占用了耳机。
- **查看记录**：打开「FreeClip 小爱助手 → 日志与诊断 → 交互记录」，点开对应时间线。可筛选、复制和导出脱敏记录。历史版本的“未确认播放”不会被回写。
- **隐私**：助手在本地检测唤醒词，事件日志不保存录音，默认不上传。识别指令和回答由手机上的小爱服务处理，可能联网。分享日志前请自行检查。
- **停用**：关闭自动监听，在 LSPosed 停用两个模块并重启。如需还原手势，通过耳机设置恢复原来的双击动作。

## 组件与反馈

关键词检测使用 [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) 和 [ONNX Runtime](https://github.com/microsoft/onnxruntime)。配套模块项目见 [DefaultAppPlus](https://github.com/Pb-ctrl/DefaultAppPlus)。

[提交问题](https://github.com/Pb-ctrl/FreeClip-Assistant/issues)时，请注明手机型号、系统和小爱版本、耳机型号、唤醒模式以及出问题的操作。请勿提交设备地址、账号、录音或完整系统日志。

## 从源码构建

使用 Windows、PowerShell 7、JDK 17、Android SDK Platform 35 和 Build Tools 37.0.0。请在干净的仓库根目录运行。准备 [Xposed API 82](https://api.xposed.info/repo/de/robv/android/xposed/api/82/api-82.jar) 和自己的单密钥签名库，示例中密钥与库使用同一密码。签名不同无法覆盖安装。

### 准备离线唤醒模型

```powershell
$ErrorActionPreference = 'Stop'
$base = 'https://github.com/k2-fsa/sherpa-onnx/releases/download'
$m = 'sherpa-onnx-kws-zipformer-zh-en-3M-2025-12-20'
Invoke-WebRequest "$base/v1.12.23/sherpa-onnx-1.12.23.aar" -OutFile wake.aar
Invoke-WebRequest "$base/kws-models/$m.tar.bz2" -OutFile model.tar.bz2
Invoke-WebRequest 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/1.9.22/kotlin-stdlib-1.9.22.jar' -OutFile kotlin.jar
if ((Get-FileHash wake.aar).Hash -ne '67AA920E08C6FB6D784009AE8C58F8A151C59041BDF77FD90BBBE56EB9522975') { throw 'AAR' }
if ((Get-FileHash model.tar.bz2).Hash -ne '68447F4FBC67E70EEE3A93961F36E81E98F47AEF73CE7E7CA00885C6CD3616A6') { throw 'Model' }
if ((Get-FileHash kotlin.jar).Hash -ne '6ABE146C27864138B874CCCCFE5F534E3EB923C99A1B7B5D45494EE5694F3E0A') { throw 'Kotlin' }
tar -xf wake.aar classes.jar jni/arm64-v8a
tar -xf model.tar.bz2
New-Item -ItemType Directory dex/lib/arm64-v8a -Force | Out-Null
Copy-Item jni/arm64-v8a/libonnxruntime.so,jni/arm64-v8a/libsherpa-onnx-jni.so dex/lib/arm64-v8a
$part = 'epoch-13-avg-2-chunk-16-left-64'
Copy-Item "$m/encoder-$part.int8.onnx" src/assets/encoder.onnx
Copy-Item "$m/decoder-$part.onnx" src/assets/decoder.onnx
Copy-Item "$m/joiner-$part.int8.onnx" src/assets/joiner.onnx
Copy-Item "$m/tokens.txt" src/assets/
```

### 编译并校验签名

```powershell
$sdk = "$env:LOCALAPPDATA/Android/Sdk"
$env:FREECLIP_PASS = Read-Host 'Keystore password' -MaskInput
try {
    ./build.ps1 -sdk $sdk -api D:/deps/api-82.jar -key D:/keys/freeclip.jks
} finally {
    $env:FREECLIP_PASS = $null
}
```

输出 `outputs/FreeClip-0.11.5.apk`。仅包含 ARM64 库。未附带额外开机守护脚本。

### 独立测试

连接已授权 ADB 的测试手机。以下命令只运行测试类，生成独立的临时目录。

```powershell
$jar = "$sdk/platforms/android-35/android.jar"
$t = New-Item -ItemType Directory ("testbin/" + [guid]::NewGuid()) -Force
javac --release 8 -encoding UTF-8 -cp $jar -d $t src/Events.java src/ListenMode.java src/Links.java src/SoftCue.java src/Tap.java src/Report.java LogTest.java
& "$sdk/build-tools/37.0.0/d8.bat" --lib $jar --min-api 31 --output "$t/test.jar" (Get-ChildItem $t -Recurse -Filter *.class).FullName
$r = "/data/local/tmp/$($t.Name)"
adb shell mkdir $r
adb push "$t/test.jar" "$r/test.jar"
adb shell "chmod 444 $r/test.jar; CLASSPATH=$r/test.jar app_process /system/bin local.freeclip.assist.LogTest $r"
```

输出 PASS 后，再用耳机检查双设备连接、入盒重连和音乐恢复。说话时请区分小爱播报音量和手机媒体音量。
