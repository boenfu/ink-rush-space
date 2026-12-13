# 在 PICO Space Pro 上试玩《墨浪突袭》

[返回游戏首页](../README.md)　·　[查看操作和计分](guide.md)

仓库含游戏源码、测试和运行所需的模型、图片及声音。要在自己的头显上玩，请从源码构建 **playtest 1.6**。准备一台已连接的 PICO Space Pro，在设备上允许调试。

## 构建和安装

项目使用 PICO Spatial SDK 6.3.4、Android SDK 35 和仓库内的 Gradle Wrapper。下面以 macOS 和 PICO CLI 6.3 自带的 JDK 21 为例，在仓库根目录执行。

```sh
export JAVA_HOME="$HOME/.pico/6.3/jdk21/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
./gradlew :app:testPlaytestUnitTest :app:assemblePlaytest
pico-cli device list
```

把下一段的 `设备序列号` 换成上一步列出的目标头显序列号。安装包在 `app/build/outputs/apk/playtest/app-playtest.apk`。

```sh
DEVICE="设备序列号"
pico-cli app install app/build/outputs/apk/playtest/app-playtest.apk -d "$DEVICE" --replace
pico-cli app launch io.inkrush.space -d "$DEVICE"
```

playtest 关闭应用调试，使用构建机器的本地调试签名。只有新旧安装包的包名和签名都相同时，才能直接覆盖安装并保留本地记录。首次启动时允许手部追踪，开启眼动追踪即可用目光选择菜单。

## 其他构建

- **Vibe Lab**　首发版号是 `V1.0.0`，对应本地试玩版 1.6。发布构建用 JDK 17 和 Android SDK 35 执行 `./gradlew assembleRelease`，生成未签名的发布包。
- **模拟器演示**　运行 `./gradlew -Preplay :app:assembleDebug`，生成独立的 `io.inkrush.space.replay`。它用预设的视线和双手数据运行同一套手势识别、教学、动画和计分代码，使用独立的初始纪录。
- **切回头显**　同一构建类型的演示版和真人版共用输出路径。运行过性能测试后，请重新执行上面的 playtest 构建命令，确认包名为 `io.inkrush.space` 再安装。

## 画面和声音

首页的[战斗短片](media/ink-rush.mp4?raw=true)、动图和结算画面来自 1.6 模拟器对局。视频按演示日志中的播放时间、音调和音量配回游戏原声。头显内的短音效还会根据声音位置和听者朝向调整左右声道。

六只墨鱼在 Blender 中建模并绑定骨骼。图鉴展示角色的游动动画，游戏还会根据命中和蓄力切换动作。小桃的中文语音由即梦生成。可以在仓库中查看[角色与场景](../app/src/main/assets/)、[教学语音](../app/src/main/assets/voice/)和[音乐与音效](../app/src/main/assets/audio/)。

## 群怪与爆墨性能对照

模拟器使用同一组手势、相同的调试构建配置，按每步 1/60 秒对照 1.5 和 1.6。两版均有 3,601 次战斗更新、259 次射击、516 个音效事件，最终同为 71,330 分。逐步核对了场上怪物、墨滴、爆墨、墨迹三角形数和激光时长。模型、骨骼、出怪节奏、射速、粒子上限和水面网格密度保持一致。

| 应用更新耗时的第 95 百分位 | 1.5 | 1.6 |
|---|---:|---:|
| 七只及以上存活 | 4.20 ms | 2.93 ms |
| 普通弹道和命中特效 | 5.08 ms | 3.19 ms |
| 至少两团爆墨重叠 | 6.01 ms | 4.27 ms |
| 激光持续期间 | 5.81 ms | 4.66 ms |
| 整局 | 4.95 ms | 3.50 ms |

每帧向 PICO 提交的动态顶点数据平均从 1.236 MB 降到 0.517 MB。Android 运行时报告的整局累计内存分配从 922 MB 降到 325 MB，垃圾回收从 113 次降到 38 次。累计分配量与同时占用的内存不同。上述耗时从采集输入到完成游戏更新，不含后续渲染和头显合成。模拟器无法测量真机显示帧率。

1.6 另用关闭应用调试的 playtest 配置复跑相同输入，整局 95% 的更新在 1.44 毫秒内完成。最长一次更新耗时 5.07 毫秒，两次更新起点之间的最长间隔为 18.24 毫秒。三次测试的每步出怪和爆墨数量均相同。

模拟器按真实时间推进的演示也跑了两局。录屏并同时构建安装包的那一局有 5 次更新间隔超过 20 毫秒。关闭录屏、停止构建后，另一局 3,599 个间隔中最长 19.57 毫秒。两局输入按实际时间采样，无法单独判断录屏或构建的影响。

**真机复查**　每局结束或应用退到后台时输出一条 `InkFrame` 总结。运行 `adb -s "$DEVICE" logcat -d -s InkFrame:I` 可以查看。按整局、七只以上、射击、爆墨和激光分组，各组依次列出采样数、更新耗时第 95 百分位（微秒，向上取整到 250 微秒）、最长更新间隔（微秒）、超过 20 毫秒的间隔数。组间可重叠。暂停期间不计时，统计不保存手势或视线数据。

**重复测试**　用 `./gradlew -Preplay -Pbench :app:assemblePlaytest` 构建固定步长的模拟器测试版，安装并启动 `io.inkrush.space.replay`，等待结算。通过 `adb -s "$EMU" logcat -d -s InkPerf:I InkFrame:I` 读取日志。每行数值依次为起始时间（纳秒）、实际更新耗时（微秒）、剩余秒数、存活怪物数、提交的顶点字节数、爆墨数、是否有弹道、激光剩余秒数。`MEM` 行记录阶段、累计分配字节和回收次数。正常手势版按真实时间推进。
