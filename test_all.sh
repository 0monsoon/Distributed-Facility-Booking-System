#!/bin/bash

# 自动化测试脚本
echo "=========================================="
echo "分布式设施预订系统 - 自动化测试"
echo "=========================================="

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

# 测试1: 基本功能测试
echo "2. 基本功能测试..."
echo "启动服务器..."
java -cp bin FacilityBookingServer -p 8888 &
SERVER_PID=$!

# 等待服务器启动
sleep 2

echo "测试基本操作..."
java -cp bin TestClient localhost 8888 << EOF
query Conference Room A
book Conference Room A 0 9 0 10 30
query Conference Room A
extend 1 30
cancel 1
quit
EOF

echo "基本功能测试完成！"
echo ""

# 停止服务器
kill $SERVER_PID
sleep 1

# 测试2: At-Least-Once 语义测试
echo "3. At-Least-Once 语义测试..."
echo "启动服务器（At-Least-Once）..."
java -cp bin FacilityBookingServer -s at-least-once -p 8888 &
SERVER_PID=$!

sleep 2

echo "测试重复请求..."
java -cp bin TestClient localhost 8888 << EOF
book Conference Room A 0 9 0 10 30
book Conference Room A 0 9 0 10 30
quit
EOF

echo "At-Least-Once 测试完成！"
echo ""

kill $SERVER_PID
sleep 1

# 测试3: At-Most-Once 语义测试
echo "4. At-Most-Once 语义测试..."
echo "启动服务器（At-Most-Once）..."
java -cp bin FacilityBookingServer -s at-most-once -p 8888 &
SERVER_PID=$!

sleep 2

echo "测试重复请求..."
java -cp bin TestClient localhost 8888 << EOF
book Conference Room B 0 14 0 15 30
book Conference Room B 0 14 0 15 30
quit
EOF

echo "At-Most-Once 测试完成！"
echo ""

kill $SERVER_PID
sleep 1

# 测试4: 消息丢失测试
echo "5. 消息丢失测试..."
echo "启动服务器（10%丢包率）..."
java -cp bin FacilityBookingServer -d 0.1 -p 8888 &
SERVER_PID=$!

sleep 2

echo "测试消息丢失..."
java -cp bin TestClient localhost 8888 << EOF
query Conference Room A
book Conference Room A 0 9 0 10 30
query Conference Room A
quit
EOF

echo "消息丢失测试完成！"
echo ""

kill $SERVER_PID
sleep 1

# 测试5: 监测功能测试
echo "6. 监测功能测试..."
echo "启动服务器..."
java -cp bin FacilityBookingServer -p 8888 &
SERVER_PID=$!

sleep 2

echo "测试监测功能..."
java -cp bin TestClient localhost 8888 << EOF
monitor Conference Room A 30000
quit
EOF

echo "监测功能测试完成！"
echo ""

kill $SERVER_PID
sleep 1

echo "=========================================="
echo "所有测试完成！"
echo "=========================================="
echo ""
echo "测试总结："
echo "✓ 基本功能测试"
echo "✓ At-Least-Once 语义测试"
echo "✓ At-Most-Once 语义测试"
echo "✓ 消息丢失测试"
echo "✓ 监测功能测试"
echo ""
echo "如需手动测试，请使用："
echo "  make run-server"
echo "  make run-client"
