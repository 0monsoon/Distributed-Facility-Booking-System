#!/bin/bash

# 详细测试EXTEND操作
echo "=========================================="
echo "测试EXTEND操作的实际效果"
echo "=========================================="

# 编译项目
make compile

# 测试At-Least-Once模式
echo "1. 测试At-Least-Once模式..."
java -cp bin FacilityBookingServer -s at-least-once -p 8888 &
SERVER_PID=$!

sleep 2

echo "创建预约..."
java -cp bin TestClient localhost 8888 << EOF
book Conference Room A 0 9 0 10 30
quit
EOF

echo "延长预约（At-Least-Once）..."
java -cp bin TestClient localhost 8888 << EOF
extend 1 30
extend 1 30
extend 1 30
quit
EOF

kill $SERVER_PID
sleep 1

# 测试At-Most-Once模式
echo "2. 测试At-Most-Once模式..."
java -cp bin FacilityBookingServer -s at-most-once -p 8888 &
SERVER_PID=$!

sleep 2

echo "创建预约..."
java -cp bin TestClient localhost 8888 << EOF
book Conference Room A 0 9 0 10 30
quit
EOF

echo "延长预约（At-Most-Once）..."
java -cp bin TestClient localhost 8888 << EOF
extend 1 30
extend 1 30
extend 1 30
quit
EOF

kill $SERVER_PID
sleep 1

echo "=========================================="
echo "测试完成！"
echo "=========================================="
