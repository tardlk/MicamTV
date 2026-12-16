# 小窗监控 0.1 · 电视独立测试版

只安装 MiCamTV-armv7.apk。适用于支持 armeabi-v7a 的 Android 5.0 及以上电视，需允许安装第三方 APK。无需电脑、NAS 或额外服务。

1. 电视与摄像头接入同一局域网，确保可联网。先在手机米家绑定设备，确认中国大陆区可看实时画面。
2. 在电视登录小米账号，按提示输入验证码。仅检测到一台时自动播放。部分验证流程或摄像头协议可能不支持，详见 DEVICES.md。
3. 默认静音。确认键切换声音，方向右键重连，返回键打开设置，可退出登录或关闭应用。

非官方客户端。通过内置 go2rtc 模块向小米发起验证。登录令牌保存在应用私有目录 session.yaml，未额外加密。退出登录或清除应用数据可移除。内部 RTSP 仅监听 127.0.0.1 随机端口，使用随机视频路径。目前只支持直播。

已检查 APK 签名、架构和桌面同源程序的模拟视频转发。未经 TCL 真机、真实账号及摄像头验证。

## 构建

macOS、JDK 17、Android SDK 30、Build Tools 35.0.0、NDK r27d、Go 1.26。设置 ANDROID_HOME、ANDROID_NDK_HOME 和 PATH，运行 bash native.sh 后运行 bash build.sh。签名文件和口令仅保留在本机 ~/.android，勿分享。

取流基于 https://github.com/AlexxIT/go2rtc/tree/v1.10.0 （MIT），自定义入口 tv.go 通过标准输入输出调用米家模块，native.sh 修改动态端口读取。播放器使用 VideoLAN LibVLC Android 3.6.5（LGPL 2.1，源码 https://code.videolan.org/videolan/libvlcjni ），使用 AndroidX collection 和 lifecycle（Apache 2.0）。构建脚本可替换 vlc.aar 后重新打包。
