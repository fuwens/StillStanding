# 偏偏不倒 · Still Standing

第九块落下，为什么第七层先倒？在这款 PICO 空间积木游戏里，玩家可以接手倒塌前的八层塔，只改最后一块的落点，试着救回整座塔。

![第 5 关「扶住偏塔」的模拟器画面。左窗显示任务，右窗预览方墩，中间是偏向一侧的塔。](docs/images/gameplay.jpg)

## 第一次体验

打开「观看演示」，点「跳到第九层」。观察哪一层先失去支撑，查看右窗复盘。再点「换我救塔」，转到侧面，等平箱前后移动到合适的位置，按 A、X 或点「落下」。可以直接重试最后一手。

也可以从「选关」进入第 5 关「扶住偏塔」。方墩放在横梁正中会压垮下层，试试让它往左靠一点。

| 操作 | 用途 |
| --- | --- |
| 左转、右转或右摇杆 | 转动塔，观察前后偏移。底盘白点指向正面 |
| 转块 90° | 改变当前积木朝向。方墩无需旋转 |
| 移动 | 暂停对局，拖动桌面或以 5 厘米为一步微调。点「完成」恢复 |
| 桌面居中 | 根据两个侧窗的实际位置恢复水平居中 |
| 回放 | 再看一次失衡过程。右窗标出失衡层、接触区和合重心 |

六个主线关卡依次引入深度判断、横梁试载、换块增高和偏塔救援。另有「救回第九层」及无尽挑战。进度、纪录和静音偏好保存在本地。游戏无需注册或联网。

## 构建和运行

版本 1.2.2（5），包名 `io.github.fuwens.stillstanding`。使用 Kotlin、Compose 和 PICO Spatial SDK 6.3.4。请使用支持 PICO OS 6 Spatial 的设备或对应模拟器，Android API 35，arm64-v8a。推荐使用手柄。

准备 JDK 21、Android SDK Platform 35 和 Build Tools 35.0.0。设置 `ANDROID_HOME` 或在本地 `local.properties` 指定 `sdk.dir`。首次构建需要联网下载 Gradle 和依赖。在仓库根目录执行以下命令。

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

安装包在 `app/build/outputs/apk/debug/app-debug.apk`。安装 PICO CLI 后，可用以下命令在已授权设备上运行。将示例中的设备 ID 换成实际值。

```sh
pico-cli device list
pico-cli app install app/build/outputs/apk/debug/app-debug.apk --replace --device "设备ID"
pico-cli app launch io.github.fuwens.stillstanding --device "设备ID"
```

构建本机签名的 Release 试玩版可执行 `./gradlew --init-script competition/playtest.gradle :app:assembleRelease`。该配置使用构建机器的 Android 开发证书，仓库不含密钥。不同证书签名的安装包无法直接覆盖安装，卸载会清除本机进度。

## 工程导航

主要 Kotlin 源码位于 [app/src/main/java/io/github/fuwens/stillstanding](app/src/main/java/io/github/fuwens/stillstanding)。

| 路径 | 内容 |
| --- | --- |
| `Main.kt`、`platform/` | 首页、游戏空间、左右两个独立窗口及应用生命周期 |
| `content/`、`ui/score/` | 关卡选择、控制栏、换块、任务和倒塌复盘 |
| `domain/model/` | 积木几何、轨迹、逐层承重、关卡参数、桌面定位 |
| `game/` | 三维积木、材质、刚体倒塌、空间音频 |
| [app/src/test](app/src/test) | 关卡可达性、偏移容差、重心判断、移动与定位测试 |
| [design/assets/app-icon](design/assets/app-icon) | 分层图标与预览 |
| [docs/prototype.html](docs/prototype.html) | 可在浏览器本地打开的关卡原型，最终交互和参数以头显版为准 |

### 如何判断倒塌

将积木拆成同密度的长方体，按体积计算质量。逐层求出上方积木的合重心，将它投影到上下两块相接的平面。投影只要在某一层压线或越界，该层就可能先失稳。判定完成后，由 PICO 刚体模拟重力和碰撞，重放时碎落轨迹可能略有不同。积木保持完整，不裁切伸出部分。

调整关卡可从 [Challenges.kt](app/src/main/java/io/github/fuwens/stillstanding/domain/model/Challenges.kt) 入手。修改后运行 [ChallengeTest](app/src/test/java/io/github/fuwens/stillstanding/ChallengeTest.kt) 和 [MovementTest](app/src/test/java/io/github/fuwens/stillstanding/MovementTest.kt)，检查轨迹、试载和参考解。
