# TestMedia

这是一个独立的最小 Android 测试应用。当前包含用于对比 `DialogFragment` 三种 Window 动画配置的测试页面：

- 自定义 `windowAnimationStyle`：透明度与缩放动画，200 ms。
- 系统默认 Dialog Window 动画。
- 独立 animation style 中将进入、退出动画都设为 `@null`。

三个入口共用同一个 `TestDialogFragment` 和 `dialog_test.xml`，只通过参数切换 Dialog 主题中的 Window 动画配置。

## 构建

使用 JDK 17：

```shell
./gradlew :app:assembleQaDebug
```

Windows：

```powershell
.\gradlew.bat :app:assembleQaDebug
```

## 核对 Window 动画

Dialog 的 `onStart()` 会以 tag `DialogWindowAnimation` 输出当前模式及 `window.attributes.windowAnimations`：

```shell
adb logcat -s DialogWindowAnimation:I
```

也可以在 Dialog 显示时执行：

```shell
adb shell dumpsys window windows
```

## 歌曲列表与播放详情

首页的媒体入口进入 `MediaActivity`，歌曲使用 RecyclerView 和 ListAdapter 展示。
点击歌曲进入 `PlaybackActivity` 并播放选中歌曲；当前歌曲行展示播放状态。
点击播放中或暂停中的当前歌曲只打开详情，保留进度与状态；点击其他歌曲、已停止或失败的歌曲会重新发起播放。
详情页展示封面、歌名、歌手、专辑、播放状态和进度，支持上下曲、播放/暂停、停止与拖动进度。
通知栏点击后进入当前播放详情，不会重新播放歌曲。退出页面仅释放媒体会话连接，不停止后台播放。
两页通过 MediaSessionConnection 连接 MusicBrowserService，不依赖具体播放器或媒体数据源。

界面验证：列表选歌、详情上下曲/暂停恢复/停止/seek、返回列表后重新打开详情，以及从通知栏恢复详情。

## ExoPlayer + SurfaceView 独立视频测试

首页点击“ExoPlayer + SurfaceView 视频测试”进入。复用项目已有 Media3 ExoPlayer 1.3.1，
默认静音循环播放后排天气的 `weather_cloudy_1.mp4`（1540×910），也可通过系统文件选择器打开本地视频。
支持播放/暂停、从头播放和恢复默认视频，按比例显示画面；退出页面释放播放器，返回页面恢复进度。
页面显示 Surface 是否创建、首帧是否到达、视频原始尺寸、播放状态和错误信息。
该入口使用普通 Activity 窗口和原生 SurfaceView，不添加圆角裁剪，也不连接音乐播放服务。
它用于建立独立播放基线，不能直接等同于 TSA 的 ExoPlayer 2.16.0、悬浮窗口或 Surface 圆角路径。

```powershell
.\gradlew.bat :app:assembleQaDebug
adb logcat -s SurfaceVideoTest:I
```

设备验证：默认视频循环、暂停恢复、从头播放、选择其他视频、选择器取消、退出重进、旋转和无效视频错误提示。
