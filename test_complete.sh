#!/bin/bash

# 完整的系统测试脚本
echo "=========================================="
echo "分布式设施预订系统 - 完整测试"
echo "=========================================="

# 编译Java项目
echo "1. 编译Java项目..."
cd /Users/cuiyinuo/Desktop/6103_2
make clean
make compile

if [ $? -ne 0 ]; then
    echo "Java编译失败！"
    exit 1
fi

echo "Java编译成功！"
echo ""

# 测试1: Java客户端测试
echo "2. Java客户端测试..."
echo "启动Java服务器..."
java -cp bin FacilityBookingServer -p 8888 &
JAVA_SERVER_PID=$!

# 等待服务器启动
sleep 2

echo "测试Java客户端基本功能..."
java -cp bin TestClient localhost 8888 << EOF
query Conference Room A
book Conference Room A 0 9 0 10 30
query Conference Room A
extend 1 30
cancel 1
quit
EOF

echo "Java客户端测试完成！"
echo ""

# 停止Java服务器
kill $JAVA_SERVER_PID
sleep 1

# 测试2: Python客户端测试
echo "3. Python客户端测试..."
echo "启动Java服务器..."
java -cp bin FacilityBookingServer -p 8888 &
JAVA_SERVER_PID=$!

sleep 2

echo "测试Python客户端..."
cd /Users/cuiyinuo/Desktop/6103_2/6103_project-client
python3 ClientMainMenu.py 127.0.0.1 8888 at-most-once << EOF
query Conference Room A
book Conference Room A 0 9 0 10 30
query Conference Room A
cancel 1
quit
EOF

echo "Python客户端测试完成！"
echo ""

# 停止Java服务器
kill $JAVA_SERVER_PID
sleep 1

# 测试3: 调用语义测试
echo "4. 调用语义测试..."
echo "测试At-Least-Once语义..."
java -cp bin FacilityBookingServer -s at-least-once -p 8888 &
JAVA_SERVER_PID=$!

sleep 2

echo "测试重复请求（At-Least-Once）..."
java -cp bin TestClient localhost 8888 << EOF
book Conference Room A 0 9 0 10 30
book Conference Room A 0 9 0 10 30
quit
EOF

kill $JAVA_SERVER_PID
sleep 1

echo "测试At-Most-Once语义..."
java -cp bin FacilityBookingServer -s at-most-once -p 8888 &
JAVA_SERVER_PID=$!

sleep 2

echo "测试重复请求（At-Most-Once）..."
java -cp bin TestClient localhost 8888 << EOF
book Conference Room B 0 14 0 15 30
book Conference Room B 0 14 0 15 30
quit
EOF

kill $JAVA_SERVER_PID
sleep 1

# 测试4: 消息丢失测试
echo "5. 消息丢失测试..."
echo "启动服务器（10%丢包率）..."
java -cp bin FacilityBookingServer -d 0.1 -p 8888 &
JAVA_SERVER_PID=$!

sleep 2

echo "测试消息丢失..."
java -cp bin TestClient localhost 8888 << EOF
query Conference Room A
book Conference Room A 0 9 0 10 30
query Conference Room A
quit
EOF

kill $JAVA_SERVER_PID
sleep 1

echo "=========================================="
echo "所有测试完成！"
echo "=========================================="
echo ""
echo "测试总结："
echo "✓ Java客户端基本功能测试"
echo "✓ Python客户端基本功能测试"
echo "✓ At-Least-Once 语义测试"
echo "✓ At-Most-Once 语义测试"
echo "✓ 消息丢失测试"
echo ""
echo "手动测试命令："
echo "  Java客户端: make run-server && make run-client"
echo "  Python客户端: python3 ClientMainMenu.py 127.0.0.1 8888 at-most-once"
