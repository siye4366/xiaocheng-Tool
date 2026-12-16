# 校程 v1.5.1

发布日期：2026-12-17  
versionCode：10501  
安装包：xiaocheng-v1.5.1.apk

## 更新

- GitHub 反馈改用 Fine-grained Token，避免 classic public_repo 权限过大
- 登录按钮打开细粒度 Token 页面，预填 Issues 权限
- Token 验证改为检查目标仓库 Issues 访问
- 用户需只选择 xiaocheng-Tool 仓库并授予 Issues: Read and write
- App 只接受 github_pat_ 开头的 Fine-grained Token，拒绝 classic Token
- 反馈限制：10-2000 字、30 秒冷却、每天最多 10 条、24 小时内拒绝重复
- GitHub 主分支已加保护，禁止强制推送和删除；开启交互限制

## 兼容

- Android 8.0（API 26）及以上
- 包名 com.xiaocheng.app
- 可直接覆盖安装 1.5.0

## 校验

APK SHA-256：ff7d330a86484fd4cb4dccffe38a5f337b3d8a6ad68b1657244dfab19a957dcd
