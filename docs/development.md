# 墨浪突袭 2.1 · 构建与试玩

[返回游戏首页](../README.md)　·　[查看玩法](guide.md)

## 先选对工程

本仓库的默认分支提供 **Unity 导出的 Android Gradle 工程**。从根目录构建即可生成 ARM64 安装包。Unity 场景、C# 工程和 Blender 源文件不在这个导出包里。

- [V2.1.0 提审提交](https://github.com/boenfu/ink-rush-space/commit/bb376a2409ccda87fddc5b0ccff192fc135e4b7c) 包含与本版主分支相同的构建文件。主分支另附玩法说明、图片和实录。
- [一代 Android Spatial 工程](https://github.com/boenfu/ink-rush-space/tree/664414055bca553aef6aecb725eb8bfcfc8f35f8) 保留了当时的构建方式、素材和性能测试说明。

入口模块是 [launcher](../launcher/build.gradle)。游戏数据和预编译原生库在 [unityLibrary](../unityLibrary/)，文件摘要在 [.vibelab-prebuilt.json](../.vibelab-prebuilt.json)。用 Gradle 打包会跳过 IL2CPP 编译。修改游戏逻辑需要从 Unity 工程重新导出。

## 在 macOS 上构建

本版使用 Unity Hub 安装的 Unity 6000.3.25f1 和 Android Build Support，包括配套 OpenJDK、Android SDK、NDK 和 Gradle 9.3.1。导出配置使用 macOS 默认安装路径，构建目标为 Android API 36，最低 API 35，NDK 为 27.2.12479018。安装目录不同的机器还需要对齐两个模块中的 ndkPath 和 [gradle.properties](../gradle.properties) 中的工具路径。

在仓库根目录运行以下命令。首次构建需要联网下载 Gradle 依赖。

```bash
player=/Applications/Unity/Hub/Editor/6000.3.25f1/PlaybackEngines/AndroidPlayer
export JAVA_HOME="$player/OpenJDK"
export ANDROID_HOME="$player/SDK"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
"$JAVA_HOME/bin/java" -cp "$player/Tools/gradle/lib/gradle-launcher-9.3.1.jar" \
  org.gradle.launcher.GradleMain --no-daemon :launcher:assembleRelease
```

成功后生成 `launcher/build/outputs/apk/release/launcher-release.apk`。本地安装包使用 Unity 默认调试证书签名，应用包名为 `io.inkrush.space`，版本名 `V2.1.0`，Android 版本码 8。

## 在 PICO 模拟器里试玩

建议使用单独的模拟器。商店版与本地包可能签名不同，遇到签名冲突时请换用空白模拟器，保留原设备的游戏和存档。

1. 启动目标 PICO 模拟器，用 `pico-cli emulator status --format json` 确认设备在线，记下 `adbDeviceId`。
2. 确认当前选中的是这台模拟器。把下面的设备标识替换为刚才查到的值，再从仓库根目录运行。

```bash
device='替换为模拟器的 adbDeviceId'
pico-cli app install launcher/build/outputs/apk/release/launcher-release.apk --device "$device"
pico-cli emulator input mode controller_right
pico-cli app launch io.inkrush.space --device "$device"
```

点一下模拟器游戏窗口，确认右手柄输入已开启。选「夜市快局」，点击任意一种图案开局。以下为默认按键。

| 操作 | 模拟器 |
| --- | --- |
| 选菜单、翻图鉴 | 鼠标左键单击 |
| 瞄准与连射 | 移动鼠标，按住左键或 U |
| 手动画符 | 按住 O，移动鼠标画图，松开装填 |
| 爆破、散射、连锁 | J、I、L |
| 穿透、追踪 | 换弹后按 Y、Del |
| 激光、暂停 | 满能量按空格，按 K 暂停或继续 |

模拟器可检查关卡、首领、连射、激光和结算。眼动落点、手势容错、双目清晰度和持续作战帧率仍需在头显上验证。

字体授权见 [ThirdPartyNotices.txt](../ThirdPartyNotices.txt)。
