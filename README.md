# 网易查（WangYiCha）

蓝色地球图标的 Android IP 纯净度与 IP 中转可视化检测工具。

## 核心功能

- 检测出口 IPv4 / IPv6，并给出 0–100 纯净度评分与 S–D 等级
- 直观展示 IP 运营商（ISP）与所属国家/组织（ASN）
- 标记家宽 / 移动 / 商业 / 机房类型，以及 Proxy / VPN / Tor 风险
- 国内外多端对比，并以可视化流程图展示 IP 中转路径
- 路由跳点追踪，高亮 CN2 / 9929 / CMI 等骨干标记
- 支持任意 IP / 域名手动查询
- 环境一致性简检，并可复制检测报告

## 下载安装

[下载 WangYiCha.apk](https://raw.githubusercontent.com/hajimiha177-boop/WangYiCha/refs/heads/main/release/WangYiCha.apk)

支持 Android 8.0 / API 26 及以上。

## 编译

需要 JDK 17+ 与 Android SDK 35。可用 Android Studio 打开本仓库后构建，或在项目根目录执行：

```bash
./gradlew assembleRelease
```

产物位于 `app/build/outputs/apk/release/app-release.apk`。
