# Workspace（工作空间）

Workspace 是一款第三方 Android 客户端，可以在手机上管理多个 NocoBase 站点和账号。每个工作空间对应一个站点和一个账号，打开后可使用该账号有权访问的页面和功能。

[下载安装包](https://github.com/charce526/workspace-android/releases) · [查看更新日志](CHANGELOG.md)

## 安装与登录

- 支持 Android 8.0 及以上版本，适用于 NocoBase 2.0 及以上版本。
- 支持使用用户名和密码登录。需要单点登录、多因素认证、验证码或第三方登录的站点可能无法直接登录。

1. 在手机上下载并安装 APK，确认手机可以访问目标站点。
2. 打开 Workspace，点「添加工作空间」，填写站点地址。如果地址包含子路径，请保留完整路径。
3. 输入账号和密码，登录后即可进入工作空间。

## 主要功能

- **管理工作空间**：为同一站点添加多个账号，设置默认工作空间，或长按拖动调整列表顺序。登录状态有效时可自动进入。
- **自定义图标**：添加或编辑工作空间时，点按图标即可从 36 个内置图标中选择。颜色可跟随主题，也可选用 8 种预设色或输入自定义色值。
- **识别站点**：连接时显示站点 Logo，无法获取时显示应用图标。更改列表图标不会影响站点 Logo。
- **查看未读消息**：在列表中查看各工作空间的未读站内消息数量，下拉或点刷新按钮更新。可为全部或单个工作空间开启或关闭此功能。
- **调整显示比例**：在「设置」的「浏览体验」中设置全局比例，也可通过悬浮球单独调整当前工作空间。支持 60%–130%，调小比例可在同一屏幕查看更多内容。
- **使用悬浮球**：快速返回首页、刷新页面或预览显示比例。悬浮球可拖动到屏幕两侧，支持记住位置和调整透明度。
- **上传与下载**：支持拍照上传、从相册或文件中多选，以及下载附件。
- **界面显示**：支持浅色和深色模式，提供中文和英文界面。

## 应用截图

| 01-无空间界面 | 02-工作空间列表 | 03-添加工作空间 | 04-编辑工作空间 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01-无空间界面.jpg" width="200" alt="01-无空间界面" /> | <img src="docs/screenshots/02-工作空间列表.jpg" width="200" alt="02-工作空间列表" /> | <img src="docs/screenshots/03-添加工作空间.jpg" width="200" alt="03-添加工作空间" /> | <img src="docs/screenshots/04-编辑工作空间.jpg" width="200" alt="04-编辑工作空间" /> |

| 05-重新登录界面 | 06-设置界面 | 07-进入工作空间 | 08-悬浮按钮和菜单 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/05-重新登录界面.jpg" width="200" alt="05-重新登录界面" /> | <img src="docs/screenshots/06-设置界面.jpg" width="200" alt="06-设置界面" /> | <img src="docs/screenshots/07-进入工作空间.jpg" width="200" alt="07-进入工作空间" /> | <img src="docs/screenshots/08-悬浮按钮和菜单.jpg" width="200" alt="08-悬浮按钮和菜单" /> |

## 隐私与数据

- 登录信息直接发送到你填写的 NocoBase 站点。使用 HTTP 时，登录信息可能被截获，建议使用 HTTPS。
- 保存在手机上的密码和登录凭据经过加密。工作空间列表、登录凭据和站点 Logo 缓存不随 Android 云备份或设备迁移转移。

## 项目开发者

- 开发者：偕作BIM
- 组织：厦门偕作建筑咨询有限公司
- 官网：https://www.xzbim.cn
- 项目仓库：https://github.com/charce526/workspace-android

## 致谢与相关项目

本项目基于 NocoBase 的开放能力开发，感谢 NocoBase 社区及贡献者提供的开源项目和文档资源。

- NocoBase 官网：https://www.nocobase.com
- NocoBase GitHub 仓库：https://github.com/nocobase/nocobase
- NocoBase 官方文档：https://docs.nocobase.com
- NocoBase 社区论坛：https://forum.nocobase.com

Workspace 是独立第三方客户端，不代表 NocoBase 官方立场。NocoBase 名称及相关商标归其各自权利人所有。

## 开源许可

本项目采用 [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) 开源。
