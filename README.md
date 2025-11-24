# 分布式设施预订系统 (Distributed Facility Booking System)

## 项目概述

这是一个基于UDP套接字的分布式设施预订系统，使用Java实现。系统支持设施查询、预订、修改、取消以及实时监测功能，并实现了两种调用语义：至少一次(at-least-once)和至多一次(at-most-once)。

## 系统架构

### 核心组件

1. **MessageFormat.java** - 消息格式处理类，对应C语言协议
2. **Facility.java** - 设施数据模型
3. **Booking.java** - 预订数据模型
4. **FacilityManager.java** - 设施管理服务
5. **CallbackManager.java** - 回调监测管理
6. **RequestHandler.java** - 请求处理器
7. **CallSemantics.java** - 调用语义管理器
8. **FacilityBookingServer.java** - 服务器主程序
9. **TestClient.java** - 测试客户端

### 消息协议

系统使用自定义的二进制消息协议，与C语言版本兼容：

- **消息头** (14字节): msgType(1) + opCode(1) + clientId(4) + requestId(4) + payloadLength(4)
- **操作码**:
  - `0x10` - 查询设施可用性 (OP_QUERY)
  - `0x11` - 预订设施 (OP_BOOK)
  - `0x12` - 取消预订 (OP_CANCEL) - 幂等操作
  - `0x13` - 延长预订 (OP_EXTEND) - 非幂等操作
  - `0x14` - 监测设施可用性 (OP_MONITOR)
  - `0x15` - 回调通知 (OP_CALLBACK)

## 功能特性

### 1. 设施管理
- 支持多个设施（会议室、演讲厅等）
- 每个设施有独立的可用性管理
- 支持一周七天的可用性查询

### 2. 预订功能
- 创建新预订
- 修改预订时间（时间偏移）
- 延长预订时间（非幂等操作）
- 取消预订（幂等操作）

### 3. 监测功能
- 客户端可注册监测特定设施
- 当设施状态变化时自动通知监测客户端
- 支持多个客户端同时监测同一设施
- 监测注册有过期时间

### 4. 调用语义
- **至少一次 (At-Least-Once)**: 重复请求会重新处理
- **至多一次 (At-Most-Once)**: 重复请求返回缓存响应
- 支持消息丢失模拟
- 请求超时管理

## 编译和运行

### 编译
```bash
make compile
```

### 运行服务器
```bash
# 默认设置
make run-server

# 自定义参数
make run-server-custom

# 使用至少一次语义
make run-server-at-least-once

# 模拟消息丢失
make run-server-with-drops
```

### 运行测试客户端
```bash
make run-client
```

### 服务器命令行参数
```bash
java -cp bin FacilityBookingServer [options]

Options:
  -p, --port <port>        Server port (default: 8888)
  -s, --semantics <type>   Call semantics: at-least-once or at-most-once
  -t, --timeout <ms>       Request timeout in milliseconds (default: 30000)
  -d, --drop <probability> Message drop probability 0.0-1.0 (default: 0.0)
  -h, --help               Show help message
```

## 使用示例

### 1. 启动服务器
```bash
# 终端1: 启动服务器
make run-server
```

### 2. 启动测试客户端
```bash
# 终端2: 启动客户端
make run-client
```

### 3. 客户端命令示例
```
> query Conference Room A
> book Conference Room A 0 9 0 10 30
> cancel 1
> extend 2 30
> monitor Conference Room A 60000
> quit
```

## 测试调用语义

### 测试至少一次语义
```bash
# 启动服务器（至少一次语义）
make run-server-at-least-once

# 在另一个终端启动客户端
make run-client
```

### 测试消息丢失
```bash
# 启动服务器（10%丢包率）
make run-server-with-drops

# 在另一个终端启动客户端
make run-client
```

## 系统特点

### 1. 协议兼容性
- 与C语言版本的消息协议完全兼容
- 支持跨语言客户端-服务器通信

### 2. 容错性
- 支持消息丢失模拟
- 请求超时处理
- 重复请求检测

### 3. 可扩展性
- 模块化设计
- 易于添加新功能
- 支持多客户端并发

### 4. 实时性
- 支持设施状态实时监测
- 自动回调通知机制

## 项目结构
```
src/
├── common/                 # C语言协议文件
│   ├── msg_format.h
│   └── msg_format.c
├── MessageFormat.java      # Java消息格式处理
├── Facility.java          # 设施数据模型
├── Booking.java           # 预订数据模型
├── FacilityManager.java   # 设施管理服务
├── CallbackManager.java   # 回调监测管理
├── RequestHandler.java    # 请求处理器
├── CallSemantics.java     # 调用语义管理
├── FacilityBookingServer.java # 服务器主程序
└── TestClient.java        # 测试客户端
```

## 注意事项

1. **端口占用**: 确保8888端口未被占用
2. **防火墙**: 确保UDP端口可访问
3. **网络延迟**: 在高延迟网络中可能需要调整超时时间
4. **内存使用**: 长时间运行会积累请求历史记录

## 故障排除

### 常见问题

1. **端口被占用**
   ```bash
   # 使用不同端口
   java -cp bin FacilityBookingServer -p 9999
   ```

2. **连接超时**
   ```bash
   # 增加超时时间
   java -cp bin FacilityBookingServer -t 60000
   ```

3. **编译错误**
   ```bash
   # 清理并重新编译
   make clean
   make compile
   ```

## 开发说明

### 添加新功能
1. 在`MessageFormat.java`中定义新的操作码
2. 在`RequestHandler.java`中添加处理逻辑
3. 在`TestClient.java`中添加测试命令

### 调试技巧
1. 使用`-d 0.0`参数禁用消息丢失模拟
2. 查看服务器控制台输出了解请求处理情况
3. 使用`make test-semantics`测试调用语义

## 许可证

本项目仅用于学术目的，请勿用于商业用途。



