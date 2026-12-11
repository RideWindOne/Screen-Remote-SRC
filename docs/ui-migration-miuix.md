# Screen Remote Miuix UI Migration

## 概述

Screen Remote Android 端已全面从 Material3 基线向 [Miuix](https://github.com/YuKongA/miuix-kotlin-multiplatform) (0.9.3) 迁移。
全部目标模块（设置体系 Phase 1、设计系统 Phase 2、Session UI Phase 3、Device Discovery Phase 4、RemoteDisplay 与会话管理子页面 Phase 5）已完成收敛，目标未迁移组件降至 0。

## 架构边界

```
core/designsystem/
├── theme/
│   ├── MiuixTheme.kt          ← ScreenRemoteMiuixTheme 兼容包装
│   ├── Theme.kt                ← MaterialTheme（应用级，未迁移页面继续使用）
│   ├── Color.kt / Typography.kt
│
├── component/
│   ├── DialogPage.kt           ← 全屏 Dialog 页面容器（已适配 Miuix）
│   ├── IOSAlertDialog.kt       ← 统一 AlertDialog 封装
│   ├── SectionTitle.kt         ← 区块标题
│   ├── LogFileItem.kt          ✅ 已迁移
│   ├── LogViewerDialog.kt      ✅ 已迁移
│   ├── GroupManagementDialog.kt ✅ 已迁移
│   ├── AddGroupDialog.kt       ✅ 已迁移
│   ├── PathSelectorDialog.kt   ✅ 已迁移
│   ├── TagFilterDialog.kt      ✅ 已迁移
│   └── ...
```

## 已迁移页面与模块

| 模块 | 页面/组件 | 状态 | 说明 |
|---|---|---|---|
| 设置体系 (Phase 1) | 设置首页、外观设置、语言设置、关于、日志管理、自定义命令、备份恢复、ADB 密钥 | ✅ | 全面采用 Miuix Card、BasicComponent、SwitchPreference 与 MiuixTextButton |
| 设计系统封装 (Phase 2) | `CommonSectionComponents`、`GroupSelectorDialogContent`、`HelpComponents`、`LogViewerDialog`、`TreeNode`、`TagFilterDialog` | ✅ | Card、Divider、TextButton 迁移至 Miuix 封装 |
| 会话管理 (Phase 3) | `SessionCard`、`FirstSessionWelcomeCard`、`AddSessionDialog`、`SessionListScreen` | ✅ | 卡片统一 `MiuixCard`，主/备用地址编辑器全面对齐 |
| 设备发现与配对 (Phase 4) | `DevicePairingDialog`、`AddDeviceDialog`、`UsbDeviceDialog`、`DeviceManagementContent` | ✅ | 配对方式、二维码、发现列表、USB 弹窗与清除历史全部迁移至 Miuix 基线 |
| 远程控制与会话子页面 (Phase 5) | `ConnectionStateOverlay`、`SessionManagementCommandPage`、`SessionManagementAppsUi`、`SessionManagementPortForwardPage`、`SessionManagementDialogs`、`SessionManagementFilesUi`、`ConnectionLatencyTestPage` | ✅ | 终端动作、抓屏预览、应用选项菜单、端口转发卡片、延迟测试卡片全面 Miuix 化 |
| 全局悬浮组件 (Phase 6) | `DebugLogOverlay`（日志悬浮球与实时日志面板）、`SessionManagementAddFab`（文件与应用管理悬浮操作按钮） | ✅ | 全面迁移为 Miuix FloatingActionButton、IconButton、Surface、Text、HorizontalDivider 与 ScreenRemoteMiuixTheme 体系，彻底移除 M3 FloatingActionButton / SmallFloatingActionButton |

## 新增文件

- `core/designsystem/theme/MiuixTheme.kt` — `ScreenRemoteMiuixTheme(themeMode)` 包装

## Miuix 依赖

```toml
# gradle/libs.versions.toml
miuix = "0.9.3"
miuix-ui = { module = "top.yukonga.miuix.kmp:miuix-ui-android", version.ref = "miuix" }
miuix-preference = { module = "top.yukonga.miuix.kmp:miuix-preference-android", version.ref = "miuix" }
```

**`miuix-blur` 不引入** — 要求 API 33，当前 `minSdk=23`。

## Material3 故意保留项

| 组件 | 原因 |
|---|---|
| `Icon` / `Icons` | Miuix 无图标系统 |
| `IconButton` | 特殊自定义场景保留 |
| `CircularProgressIndicator` | Miuix 无对应组件 |
| `OutlinedTextField` | AdbKeyDialog 密钥编辑框，Miuix 无对应 |
| `Surface` | CustomCommands 浮层 |
| `Card` / `CardDefaults` | AboutScreen 版本/捐赠信息卡片（内嵌风格） |
| `FilterChip` | LogViewerDialog TAG 过滤器 |
| `Badge` / `BadgedBox` | LogViewerDialog 过滤器计数 |
| `MaterialTheme.colorScheme` | 主页面文本颜色（与应用级 MaterialTheme 一致） |
| `MaterialTheme.typography` | OutlinedTextField textStyle |

## 已知问题

| 问题 | 严重度 | 说明 |
|---|---|---|
| Miuix 0.9.x Experimental | 中 | API 可能变化，业务页面必须通过设计系统边界访问 |
| BasicComponent 默认高度 56dp | 中 | 项目基线 40dp，需外层约束 `Modifier.height(AppDimens.listItemHeight)` |
| TextButton 默认样式过重 | 中 | 已通过 `ButtonDefaults.textButtonColors` 显式控制 |
| 危险操作颜色 | 中 | 必须显式使用 `AppColors.warning`，不能依赖默认 |
| Miuix 字重偏高 | 低 | 长文本/小屏需真机验证 |
| 日志 10→1 未解释 | 低 | 代码无启动自动清理；最可能是用户点击了"清除旧日志" |

## 迁移规则

1. **每个页面必须包裹 `ScreenRemoteMiuixTheme(themeMode)`**
2. **Dialog 按钮统一使用 `MiuixTextButton` + `ButtonDefaults.textButtonColors`**
3. **危险操作按钮使用 `AppColors.warning` 而非 `MaterialTheme.colorScheme.error`**
4. **Miuix Card 使用 `cornerRadius = AppDimens.cardCornerRadius`**
5. **列表项高度固定 `Modifier.height(AppDimens.listItemHeight)`**
6. **Divider 使用 `MiuixHorizontalDivider` + `thickness = 0.5.dp`**
7. **业务页面禁止直接 `import androidx.compose.material3.*`（Phase 2 目标）**

## 下一阶段计划

### Phase 2: Miuix DesignSystem 封装层
- 抽象 `MiuixSectionCard` / `MiuixSettingsItem` / `MiuixDialog` / `MiuixDangerAction`
- 业务页面只 import `core.designsystem.*`

### Phase 3: Session UI 迁移
- SessionCard → Miuix Card
- Session 首页工具栏/搜索/过滤
- 不动 scrcpy renderer / decoder / ADB

### Phase 4: Device Discovery
- 搜索框/扫描状态/设备条目
- ADB 扫描逻辑不动

### Phase 5: RemoteDisplay
- 只迁菜单/Dialog/overlay
- 不动视频渲染和手势层
