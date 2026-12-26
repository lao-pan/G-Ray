# G-Ray for GTNH

[English](README.en.md) · [MIT 许可证](LICENSE)

<img src="docs/images/g-ray-cover.png" alt="G-Ray 封面" width="480">

看楼下机器再也不用拆地板了！G-Ray 是给 Minecraft 1.7.10（特指 GTNH）做的客户端 Mod，可以临时隐藏挡视线的方块。

## 功能

- 按方块类型设置显示或隐藏，可以保存成预设并绑定快捷键。
- 支持关键词、通配符和矿物词典搜索，可批量修改结果。
- 也可以用来找矿、看洞穴或开全亮。

![G-Ray 在 GTNH 中的实机截图](docs/images/g-ray-in-game.png)

## 安装与使用

G-Ray 0.1.4 支持 GTNH 2.9.2 和 2.9.3，需要 Angelica 的 Celeritas 渲染器和 GregTech。透视和洞穴模式自带增亮，也可以单独开启全亮。开启光影时，增亮效果取决于光影包的夜视实现。能否兼容其他版本取决于实际使用的接口。关键接口缺失或变化时，启动日志会指出具体原因。服务端不用装。

1. 从 [GitHub Releases](https://github.com/lao-pan/G-Ray/releases) 下载 G-Ray 的 `.jar`，放进客户端实例的 `.minecraft/mods`。
2. 进游戏按 `Insert`（默认）打开方块配置菜单，搜索并选择要显示/隐藏的方块，可自定义不同模式。
3. 点「启用」看效果，也可以给这套预设绑个快捷键。默认 `X` 开关透视，`C` 开关洞穴模式，`L` 切换全亮。

装有 NECH（或内置 NECH 的 NEIGuess）时，普通关键词也可以用拼音或首字母匹配方块显示名，无需改其他 Mod 的配置。

G-Ray 只使用 `config/grayxray.cfg`，第一次在游戏里保存设置时会生成。如果配置无法读取，本次启动使用默认设置，并保留原文件。

## 注意

禁止在公开场合讨论或宣传本 Mod。多人服务器上须经服主明确允许再使用。因使用本 Mod 触发反作弊而被踢出、封禁等，后果由使用者自行承担，与作者无关。
