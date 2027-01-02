window.modThemes.chunk = {
  heading: ['区块预生成','cube','Chunky  ·  开局、移动与传送任务',1,'#c3bafa'],
  icons: ['cube','play','compass']
}

// 预览使用独立的数据副本，初值与重置值分开保存。
window.menus.chunk = [
  {"id": "enabled", "group": "自动任务", "name": "启用自动 Chunky", "type": "BOOLEAN", "default": true, "value": false, "desc": "关闭后不再根据玩家位置定时创建预生成任务。"},
  {"id": "profile", "group": "自动任务", "name": "生成模式", "type": "ENUM", "default": "playable", "value": "playable", "desc": "选择预生成任务占用的工作线程规模。", "choices": {"playable": "温和", "balanced": "稍快", "aggressive": "激进"}},
  {"id": "radiusChunks", "group": "自动任务", "name": "半径（区块）", "type": "INT", "default": 64, "value": 32, "desc": "常规任务的 Chunky 半径　64 区块约等于 1024 方块。", "min": 1.0, "max": 8192.0},
  {"id": "intervalMinutes", "group": "自动任务", "name": "间隔（分钟）", "type": "INT", "default": 30, "value": 30, "desc": "每次检查是否需要重新建立预生成任务的间隔。", "min": 1.0, "max": 1440.0},
  {"id": "movementThresholdChunks", "group": "自动任务", "name": "移动阈值（区块）", "type": "INT", "default": 32, "value": 32, "desc": "玩家没有离开这个区块距离时，不创建新任务。", "min": 0.0, "max": 8192.0},
  {"id": "bossBarDisplayMode", "group": "自动任务", "name": "Chunky 进度条显示", "type": "ENUM", "default": "always", "value": "always", "desc": "控制预生成时屏幕上方的进度条。", "choices": {"always": "总是显示", "inventory": "打开背包时显示", "hidden": "隐藏"}},
  {"id": "forceLoadExistingChunks", "group": "自动任务", "name": "补齐玩家视距与远景接缝", "type": "BOOLEAN", "default": true, "value": false, "desc": "让 Chunky 也处理已生成区块，避免真实视距边缘和 Voxy 远景之间留空带。"},
  {"id": "chunkyEscPausedFpsLimit", "group": "自动任务", "name": "ESC 暂停帧率上限", "type": "INT", "default": 1, "value": 30, "desc": "仅 Chunky 运行且打开 ESC 菜单时生效。0 表示完全不限制，1 保持极速模式。", "min": 0.0, "max": 260.0},
  {"id": "chunkyNbtCompressionLevel", "group": "自动任务", "name": "区块压缩级别", "type": "INT", "default": 1, "value": 1, "desc": "写盘时 zlib 压缩级别。1=速度优先（默认，比原版快约 3.8 倍），0=不压缩（最快，但存档体积约 3.75 倍），6=MC 原版默认。", "min": 0.0, "max": 9.0},
  {"id": "startupAggressive", "group": "开局任务", "name": "每个世界首次启动任务", "type": "BOOLEAN", "default": true, "value": false, "desc": "同一个存档只会跑一次。需要重跑时删除存档里的 plaincraft-chunky-autogen-startup.properties。"},
  {"id": "startupRadiusChunks", "group": "开局任务", "name": "开局半径（区块）", "type": "INT", "default": 64, "value": 32, "desc": "新世界首次进入时使用的半径。", "min": 1.0, "max": 8192.0},
  {"id": "startupWorkingCount", "group": "开局任务", "name": "开局工作数", "type": "INT", "default": 96, "value": 4, "desc": "0 表示使用 Chunky 默认并发。值越大越快，CPU 抢占也越明显。", "min": 0.0, "max": 2048.0},
  {"id": "steadyWorkingCount", "group": "开局任务", "name": "常规工作数", "type": "INT", "default": 64, "value": 46, "desc": "开局后续任务使用的工作数。", "min": 0.0, "max": 2048.0},
  {"id": "startupDelaySeconds", "group": "开局任务", "name": "开局延迟（秒）", "type": "INT", "default": 45, "value": 90, "desc": "进入存档后延迟多久开始首次预生成。", "min": 1.0, "max": 3600.0},
  {"id": "teleportAutoTaskEnabled", "group": "传送和维度切换", "name": "跨维度/远距离传送后自动预生成", "type": "BOOLEAN", "default": true, "value": false, "desc": "适合 Immersive Gateways 这类跨地点传送。普通近距离移动不触发。"},
  {"id": "teleportRadiusChunks", "group": "传送和维度切换", "name": "传送半径（区块）", "type": "INT", "default": 64, "value": 48, "desc": "传送或切维度后以玩家为中心预生成的半径。", "min": 1.0, "max": 8192.0},
  {"id": "teleportWorkingCount", "group": "传送和维度切换", "name": "传送工作数", "type": "INT", "default": 64, "value": 12, "desc": "0 表示使用常规工作数。", "min": 0.0, "max": 2048.0},
  {"id": "teleportDistanceThresholdChunks", "group": "传送和维度切换", "name": "远距离判定（区块）", "type": "INT", "default": 48, "value": 10, "desc": "同一维度内单次位移超过这个距离时才当成远距离传送。", "min": 1.0, "max": 8192.0},
  {"id": "teleportCooldownMinutes", "group": "传送和维度切换", "name": "传送冷却（分钟）", "type": "INT", "default": 0, "value": 0, "desc": "0 表示无冷却，每次符合条件的传送都能立即创建任务。", "min": 0.0, "max": 1440.0}
]
