## 变更说明

请简述本次 PR 的改动目的与核心实现。

## 影响范围

- [ ] 预生成任务调度 / 命令 / 手动界面
- [ ] 自适应并发与背压（`AdaptiveChunkController` / Voxy / OpenCL）
- [ ] 昼夜冻结（`ChunkyTimeFreeze`）
- [ ] RoadWeaver API 信号暴露或兼容桥
- [ ] 文档 / 注释 / 构建脚本

## 自检清单

- [ ] 已验证离线 Gradle 编译通过（未引入未声明的硬编码本地路径）
- [ ] 若改动 Mixin 目标或方法签名，已在隔离环境确认无注入失败
- [ ] 若新增配置项或命令，已同步更新 `README.md` 与 `docs/`
- [ ] 未提交任何 `build/`、本地恢复流水线中间 JAR、个人绝对路径或日志产物
