# 琉璃音乐项目 AI 更新与版本号强制规范

每当对 **琉璃音乐**（源码位于 `D:\liuli_env\project`，包名 `com.liuli.music`）做出任何代码、UI、素材或配置修改并重新打包 APK 时，AI **必须**严格执行以下版本号更新流程：

1. **强制递增版本号（十进制满十进一，按修改次数递增）**
   - 打开 `D:\liuli_env\project\app\build.gradle.kts`：
     - `versionCode` 在当前值基础上 **`+1`**（`versionCode = N + 1`，其中 `N` 为累计修改次数）。
     - `versionName` 采用**十进制满十进一**规则（**每 10 个小版本进 1 个大版本**）：`major = 1 + (N / 100)`，`minor = (N / 10) % 10`，`patch = N % 10`，格式 `"$major.$minor.$patch"`。
     - 递增示例：`1.0.9` (N=9) → `1.1.0` (N=10) → `1.1.1` (N=11) → …… → `1.1.9` (N=19) → `1.2.0` (N=20) → …… → `1.9.9` (N=99) → `2.0.0` (N=100)。不可出现 `1.0.10` 这类不进位版本号，也不可复用旧版本号。
2. **强制记录更新备注**
   - 在 `D:\liuli_env\project\CHANGELOG.md` 顶部追加一条新版本记录，写明版本号、Build 号、累计第几次修改、日期及具体改动点。
   - 同步更新 `D:\liuli_env\project\app\src\main\java\com\liuli\music\ui\screens\SettingsScreen.kt` 中「关于」分组下的最新更新摘要。
3. **带版本号命名输出 APK 并保持原版签名**
   - 编译 `assembleRelease` 后，**必须**使用原版匹配签名证书 `D:\liuli_env\android-user-home\debug.keystore`（密码 `android`，别名 `androiddebugkey`）通过 `apksigner.jar` 重新签名，保证覆盖安装不丢用户歌单与登录 Cookie。
   - 导出文件名必须带最新版本号：`琉璃音乐_v<versionName>_美化版.apk`（同步输出至 `D:\deepseek默认工作区\` 与 `D:\Gemini默认工作\`）。
4. **验证版本生效**
   - 在模拟器（MuMu `127.0.0.1:16416`）安装验收后，核对新版本能正常覆盖安装且无崩溃日志，回复用户时明确标出本次新版本号与变更备注。
