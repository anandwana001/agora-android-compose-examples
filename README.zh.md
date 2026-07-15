# Agora Android Compose API Examples

*[English](README.md) | 中文*

这是一个基于 Jetpack Compose 的 Agora RTC Android 示例项目，用一组独立页面演示常见 Agora API 的使用方式，适合参考现代 Compose 应用中的 RTC 集成方式。

## 内容概览

- 基础音频、视频加入频道示例。
- Token 输入和基于 App Certificate 的演示 Token 生成流程。
- 直播、RTMP 推流、媒体 metadata、频道加密、媒体录制、媒体播放器、屏幕共享、画中画、空间音频、数据流等示例。
- 自定义音频/视频采集与渲染示例。
- Compose 导航、通用控件，以及视频分辨率、帧率、方向、区域设置页面。

## 文档

主要文档位于 `docs/`：

- [Setup Guide](docs/SETUP.md)：环境准备、Agora 配置、构建运行、本地 SDK。
- [Architecture](docs/ARCHITECTURE.md)：项目结构、导航、示例注册、生命周期和状态管理。
- [Feature Guide](docs/FEATURE_GUIDE.md)：Agora 术语和当前所有示例功能的解释。
- [Sample Catalog](docs/SAMPLES.md)：所有示例的功能和源码位置。
- [Development Guide](docs/DEVELOPMENT.md)：开发命令、编码约定、添加新示例、发布注意事项。
- [Troubleshooting](docs/TROUBLESHOOTING.md)：常见构建、权限、Token 和运行问题。

## 快速开始

1. 克隆仓库，并用 Android Studio 打开。
2. 通过 [Agora signup/login](https://sso2.agora.io/en/signup?utm=akshay) 登录或注册 Agora 账号，创建或选择项目，然后复制 App ID 和可选的 App Certificate。
3. 在项目根目录创建或编辑 `local.properties`：

   ```properties
   sdk.dir=/path/to/Android/Sdk
   AGORA_APP_ID=your_agora_app_id
   AGORA_APP_CERT=your_agora_app_certificate_optional
   ```

4. 构建并安装：

   ```bash
   ./gradlew assembleDebug
   ./gradlew installDebug
   ```

5. 在真机或模拟器上打开 **APIExample-Compose**。

`AGORA_APP_ID` 必填。`AGORA_APP_CERT` 仅用于本地演示 Token 生成。生产环境请在服务端生成 Token，不要在客户端内置 App Certificate。

## 常用命令

```bash
./gradlew assembleDebug          # 构建 debug APK
./gradlew installDebug           # 安装到已连接设备
./gradlew test                   # 运行本地单元测试
./gradlew connectedAndroidTest   # 运行设备测试
```

## 安全提示

- 不要提交 `local.properties`。
- 不要提交 keystore、签名密码、App Certificate、Token、APK 或 AAB。
- 示例 Token 工具只适合本地演示，生产环境应使用可信服务端生成 Token。

## 支持

- Agora 文档：[docs.agora.io](https://docs.agora.io/)
- Agora 示例：[github.com/AgoraIO](https://github.com/AgoraIO)
- 示例问题反馈：[AgoraIO/API-Examples issues](https://github.com/AgoraIO/API-Examples/issues)

## License

MIT License，详见 [LICENSE](LICENSE)。
