import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Java版本的消息格式类，对应C语言的协议
 * 实现消息的编组和解组功能
 */
public class MessageFormat {
    
    // 消息类型常量
    public static final byte MSG_REQUEST = 1;
    public static final byte MSG_RESPONSE = 2;
    public static final byte MSG_ERROR = 3;
    
    // 操作码常量
    public static final byte OP_QUERY = 0x10;    // 查询设施可用性
    public static final byte OP_BOOK = 0x11;     // 预订设施
    public static final byte OP_CANCEL = 0x12;   // 取消预订 (幂等)
    public static final byte OP_EXTEND = 0x13;   // 延长预订 (非幂等)
    public static final byte OP_MONITOR = 0x14;  // 监测设施可用性
    public static final byte OP_CALLBACK = 0x15; // 回调通知
    
    // 消息头结构 (14字节)
    public static class MessageHeader {
        public byte msgType;        // 1字节
        public byte opCode;         // 1字节
        public int clientId;        // 4字节
        public int requestId;       // 4字节
        public int payloadLength;   // 4字节
        
        public MessageHeader() {}
        
        public MessageHeader(byte msgType, byte opCode, int clientId, int requestId, int payloadLength) {
            this.msgType = msgType;
            this.opCode = opCode;
            this.clientId = clientId;
            this.requestId = requestId;
            this.payloadLength = payloadLength;
        }
    }
    
    /**
     * 编码字符串到字节数组
     * 格式: [长度(2字节)][字符串内容]
     */
    public static int encodeString(byte[] buf, int offset, String str) {
        if (str == null) str = "";
        byte[] strBytes = str.getBytes();
        int len = strBytes.length;
        
        // 写入长度 (2字节，大端序)
        buf[offset] = (byte) ((len >> 8) & 0xFF);
        buf[offset + 1] = (byte) (len & 0xFF);
        
        // 写入字符串内容
        System.arraycopy(strBytes, 0, buf, offset + 2, len);
        
        return offset + 2 + len;
    }
    
    /**
     * 从字节数组解码字符串
     */
    public static int decodeString(byte[] buf, int offset, int maxLen) {
        // 读取长度 (2字节，大端序)
        int len = ((buf[offset] & 0xFF) << 8) | (buf[offset + 1] & 0xFF);
        
        if (len >= maxLen) len = maxLen - 1;
        
        return offset + 2 + len;
    }
    
    /**
     * 获取字符串内容
     */
    public static String getString(byte[] buf, int offset) {
        int len = ((buf[offset] & 0xFF) << 8) | (buf[offset + 1] & 0xFF);
        return new String(buf, offset + 2, len);
    }
    
    /**
     * 编码32位整数到字节数组 (大端序)
     */
    public static int encodeUInt32(byte[] buf, int offset, int value) {
        buf[offset] = (byte) ((value >> 24) & 0xFF);
        buf[offset + 1] = (byte) ((value >> 16) & 0xFF);
        buf[offset + 2] = (byte) ((value >> 8) & 0xFF);
        buf[offset + 3] = (byte) (value & 0xFF);
        return offset + 4;
    }
    
    /**
     * 从字节数组解码32位整数 (大端序)
     */
    public static int decodeUInt32(byte[] buf, int offset) {
        return ((buf[offset] & 0xFF) << 24) |
               ((buf[offset + 1] & 0xFF) << 16) |
               ((buf[offset + 2] & 0xFF) << 8) |
               (buf[offset + 3] & 0xFF);
    }
    
    /**
     * 编码消息头到字节数组
     * 格式: [msgType(1)][opCode(1)][clientId(4)][requestId(4)][payloadLength(4)]
     */
    public static int encodeHeader(byte[] buf, MessageHeader header) {
        int offset = 0;
        buf[offset++] = header.msgType;
        buf[offset++] = header.opCode;
        offset = encodeUInt32(buf, offset, header.clientId);
        offset = encodeUInt32(buf, offset, header.requestId);
        offset = encodeUInt32(buf, offset, header.payloadLength);
        return 14; // 消息头固定14字节
    }
    
    /**
     * 从字节数组解码消息头
     */
    public static MessageHeader decodeHeader(byte[] buf, int bufLen) {
        if (bufLen < 14) {
            throw new IllegalArgumentException("Buffer too short for message header");
        }
        
        MessageHeader header = new MessageHeader();
        int offset = 0;
        header.msgType = buf[offset++];
        header.opCode = buf[offset++];
        header.clientId = decodeUInt32(buf, offset);
        offset += 4;
        header.requestId = decodeUInt32(buf, offset);
        offset += 4;
        header.payloadLength = decodeUInt32(buf, offset);
        
        return header;
    }
    
    /**
     * 编码时间信息 (day + hour + minute)
     */
    public static int encodeTime(byte[] buf, int offset, int day, int hour, int minute) {
        buf[offset++] = (byte) day;
        buf[offset++] = (byte) hour;
        buf[offset++] = (byte) minute;
        return offset;
    }
    
    /**
     * 解码时间信息
     */
    public static int[] decodeTime(byte[] buf, int offset) {
        return new int[]{
            buf[offset] & 0xFF,
            buf[offset + 1] & 0xFF,
            buf[offset + 2] & 0xFF
        };
    }
    
    /**
     * 计算字符串编码后的长度
     */
    public static int getStringEncodedLength(String str) {
        if (str == null) return 2; // 只有长度字段
        return 2 + str.getBytes().length;
    }
}



