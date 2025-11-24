#!/bin/bash

# 分布式设施预订系统演示脚本

echo "=========================================="
echo "分布式设施预订系统演示"
echo "=========================================="

# 检查Java是否安装
if ! command -v java &> /dev/null; then
    echo "错误: 未找到Java，请先安装Java"
    exit 1
fi

# 编译项目
echo "1. 编译项目..."
make clean
make compile

if [ $? -ne 0 ]; then
    echo "编译失败！"
    exit 1
fi

echo "编译成功！"
echo ""

# 显示帮助信息
echo "2. 显示服务器帮助信息..."
java -cp bin FacilityBookingServer -h
echo ""

# 显示可用的make目标
echo "3. 可用的make目标:"
make help
echo ""

echo "=========================================="
echo "演示完成！"
echo ""
echo "要运行服务器，请使用以下命令之一："
echo "  make run-server                    # 默认设置"
echo "  make run-server-at-least-once      # 至少一次语义"
echo "  make run-server-with-drops         # 模拟消息丢失"
echo ""
echo "要运行测试客户端，请使用："
echo "  make run-client"
echo ""
echo "客户端命令示例："
echo "  query Conference Room A"
echo "  book Conference Room A 0 9 0 10 30"
echo "  cancel 1"
echo "  extend 2 30"
echo "  monitor Conference Room A 60000"
echo "  quit"
echo "=========================================="



