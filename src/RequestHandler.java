import java.net.InetAddress;
import java.util.*;

/**
 * 请求处理器
 * 负责解析客户端请求并调用相应的服务
 */
public class RequestHandler {
    private FacilityManager facilityManager;
    private CallbackManager callbackManager;
    
    public RequestHandler(FacilityManager facilityManager, CallbackManager callbackManager) {
        this.facilityManager = facilityManager;
        this.callbackManager = callbackManager;
    }
    
    /**
     * 处理客户端请求
     */
    public byte[] handleRequest(byte[] requestData, InetAddress clientAddress, int clientPort) {
        try {
            // 解析消息头
            MessageFormat.MessageHeader header = MessageFormat.decodeHeader(requestData, requestData.length);
            
            // 解析载荷
            byte[] payload = new byte[header.payloadLength];
            System.arraycopy(requestData, 14, payload, 0, header.payloadLength);
            
            System.out.println("Received request: Client=" + header.clientId + 
                             ", RequestId=" + header.requestId + 
                             ", OpCode=" + String.format("0x%02X", header.opCode) +
                             ", From=" + clientAddress + ":" + clientPort);
            
            // 根据操作码处理请求
            byte[] response = null;
            // 兼容客户端可能发送的简化操作码(1..5)，统一映射到协议操作码
            byte op = header.opCode;
            if (op >= 1 && op <= 5) {
                switch (op) {
                    case 1: op = MessageFormat.OP_QUERY; break;
                    case 2: op = MessageFormat.OP_BOOK; break;
                    case 3: op = MessageFormat.OP_CANCEL; break;
                    case 4: op = MessageFormat.OP_EXTEND; break;
                    case 5: op = MessageFormat.OP_MONITOR; break;
                }
            }

            switch (op) {
                case MessageFormat.OP_QUERY:
                    response = handleQueryRequest(header, payload);
                    break;
                case MessageFormat.OP_BOOK:
                    response = handleBookRequest(header, payload);
                    break;
                case MessageFormat.OP_CANCEL:
                    response = handleCancelRequest(header, payload);
                    break;
                case MessageFormat.OP_EXTEND:
                    response = handleExtendRequest(header, payload);
                    break;
                case MessageFormat.OP_MONITOR:
                    response = handleMonitorRequest(header, payload, clientAddress, clientPort);
                    break;
                default:
                    response = createErrorResponse(header, "Unknown operation code");
            }
            
            return response;
            
        } catch (Exception e) {
            System.err.println("Error handling request: " + e.getMessage());
            e.printStackTrace();
            return createErrorResponse(null, "Internal server error");
        }
    }
    
    /**
     * 处理查询请求
     */
    private byte[] handleQueryRequest(MessageFormat.MessageHeader header, byte[] payload) {
        try {
            int offset = 0;
            
            // 解析设施名称
            String facilityName = MessageFormat.getString(payload, offset);
            offset = MessageFormat.decodeString(payload, offset, payload.length);
            
            // 解析查询的日期数量
            int dayCount = MessageFormat.decodeUInt32(payload, offset);
            offset += 4;
            
            // 解析日期列表
            List<Integer> days = new ArrayList<>();
            for (int i = 0; i < dayCount; i++) {
                int day = payload[offset++] & 0xFF;
                days.add(day);
            }
            
            // 查询可用性
            Map<String, List<Facility.TimeSlot>> availability;
            if (days.isEmpty()) {
                // 查询一周的可用性
                availability = facilityManager.queryWeeklyAvailability(facilityName);
            } else {
                // 查询指定日期的可用性
                availability = facilityManager.queryAvailability(facilityName, days);
            }
            
            if (availability == null) {
                return createErrorResponse(header, "Facility not found: " + facilityName);
            }
            
            return createQueryResponse(header, facilityName, availability);
            
        } catch (Exception e) {
            return createErrorResponse(header, "Invalid query request format");
        }
    }
    
    /**
     * 处理预订请求
     */
    private byte[] handleBookRequest(MessageFormat.MessageHeader header, byte[] payload) {
        try {
            int offset = 0;
            
            // 解析设施名称
            String facilityName = MessageFormat.getString(payload, offset);
            offset = MessageFormat.decodeString(payload, offset, payload.length);
            
            // 解析时间信息
            int[] timeInfo = MessageFormat.decodeTime(payload, offset);
            int day = timeInfo[0];
            int startHour = timeInfo[1];
            int startMinute = timeInfo[2];
            offset += 3;
            
            timeInfo = MessageFormat.decodeTime(payload, offset);
            // 客户端也会为结束时间编码一个 day 字段，但通常与开始时间相同，这里忽略 day，仅取小时和分钟
            int endHour = timeInfo[1];
            int endMinute = timeInfo[2];
            
            // 创建预订
            Booking booking = facilityManager.bookFacility(header.clientId, facilityName, day,
                                                         startHour, startMinute, endHour, endMinute);
            
            if (booking == null) {
                return createErrorResponse(header, "Booking failed: facility not found or time conflict");
            }
            
            // 通知监测客户端
            callbackManager.notifyFacilityChange(facilityName);
            
            return createBookResponse(header, booking);
            
        } catch (Exception e) {
            return createErrorResponse(header, "Invalid booking request format");
        }
    }
    
    /**
     * 处理取消预订请求（幂等操作）
     */
    private byte[] handleCancelRequest(MessageFormat.MessageHeader header, byte[] payload) {
        try {
            // 解析预订ID
            int bookingId = MessageFormat.decodeUInt32(payload, 0);
            
            // 在取消前找出所属设施名，便于回调
            String facilityName = facilityManager.getFacilityNameForBooking(bookingId);
            // 取消预订
            boolean success = facilityManager.cancelBooking(bookingId);
            
            if (!success) {
                return createErrorResponse(header, "Booking not found: " + bookingId);
            }
            
            // 通知监测客户端（使用取消前找到的设施名）
            if (facilityName != null) {
                callbackManager.notifyFacilityChange(facilityName);
            }
            
            return createCancelResponse(header, bookingId);
            
        } catch (Exception e) {
            return createErrorResponse(header, "Invalid cancel request format");
        }
    }
    
    /**
     * 处理延长预订请求（非幂等操作）
     */
    private byte[] handleExtendRequest(MessageFormat.MessageHeader header, byte[] payload) {
        try {
            int offset = 0;
            
            // 解析预订ID
            int bookingId = MessageFormat.decodeUInt32(payload, offset);
            offset += 4;
            
            // 解析延长时间（分钟）
            int extendMinutes = MessageFormat.decodeUInt32(payload, offset);
            
            // 延长预订
            boolean success = facilityManager.extendBooking(bookingId, extendMinutes);
            
            if (!success) {
                return createErrorResponse(header, "Extend booking failed: booking not found or time conflict");
            }
            
            // 获取被修改的预订信息以通知监测客户端
            Booking booking = facilityManager.getBooking(bookingId);
            if (booking != null) {
                callbackManager.notifyFacilityChange(booking.getFacilityName());
            }
            
            return createExtendResponse(header, bookingId, extendMinutes);
            
        } catch (Exception e) {
            return createErrorResponse(header, "Invalid extend request format");
        }
    }
    
    /**
     * 处理监测请求
     */
    private byte[] handleMonitorRequest(MessageFormat.MessageHeader header, byte[] payload, 
                                      InetAddress clientAddress, int clientPort) {
        try {
            int offset = 0;
            
            // 解析设施名称
            String facilityName = MessageFormat.getString(payload, offset);
            offset = MessageFormat.decodeString(payload, offset, payload.length);
            
            // 解析监测持续时间（毫秒）
            long duration = MessageFormat.decodeUInt32(payload, offset) & 0xFFFFFFFFL;
            
            // 注册监测
            boolean success = callbackManager.registerMonitor(header.clientId, clientAddress, clientPort, 
                                                            duration, facilityName);
            
            if (!success) {
                return createErrorResponse(header, "Monitor registration failed: facility not found");
            }
            
            return createMonitorResponse(header, facilityName, duration);
            
        } catch (Exception e) {
            return createErrorResponse(header, "Invalid monitor request format");
        }
    }
    
    /**
     * 创建查询响应
     */
    private byte[] createQueryResponse(MessageFormat.MessageHeader header, String facilityName, 
                                     Map<String, List<Facility.TimeSlot>> availability) {
        // 为了与Python客户端的打印逻辑兼容，这里将查询结果以人类可读的文本形式返回，
        // 并使用 2 字节长度前缀的字符串作为负载，便于其 decode_string 解码与展示。
        StringBuilder sb = new StringBuilder();
        sb.append("Facility: ").append(facilityName).append('\n');
        for (Map.Entry<String, List<Facility.TimeSlot>> entry : availability.entrySet()) {
            sb.append(entry.getKey()).append(" -> ");
            List<Facility.TimeSlot> slots = entry.getValue();
            if (slots.isEmpty()) {
                sb.append("No availability");
            } else {
                for (int i = 0; i < slots.size(); i++) {
                    Facility.TimeSlot s = slots.get(i);
                    sb.append(String.format("%02d:%02d-%02d:%02d", s.getStartHour(), s.getStartMinute(), s.getEndHour(), s.getEndMinute()));
                    if (i < slots.size() - 1) sb.append(", ");
                }
            }
            sb.append('\n');
        }

        String text = sb.toString();
        int payloadLen = MessageFormat.getStringEncodedLength(text);
        byte[] response = new byte[14 + payloadLen];
        int offset = 0;

        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_RESPONSE, MessageFormat.OP_QUERY, header.clientId, header.requestId, payloadLen);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, text);

        return response;
    }
    
    /**
     * 创建预订响应
     */
    private byte[] createBookResponse(MessageFormat.MessageHeader header, Booking booking) {
        String text = "Booking ID: " + booking.getId();
        int payloadLen = MessageFormat.getStringEncodedLength(text);
        byte[] response = new byte[14 + payloadLen];
        int offset = 0;

        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_RESPONSE, MessageFormat.OP_BOOK, header.clientId, header.requestId, payloadLen);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, text);

        return response;
    }
    
    /**
     * 创建取消响应
     */
    private byte[] createCancelResponse(MessageFormat.MessageHeader header, int bookingId) {
        String text = "Canceled Booking ID: " + bookingId;
        int payloadLen = MessageFormat.getStringEncodedLength(text);
        byte[] response = new byte[14 + payloadLen];
        int offset = 0;

        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_RESPONSE, MessageFormat.OP_CANCEL, header.clientId, header.requestId, payloadLen);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, text);

        return response;
    }
    
    /**
     * 创建延长响应
     */
    private byte[] createExtendResponse(MessageFormat.MessageHeader header, int bookingId, int extendMinutes) {
        String text = "Extended Booking ID: " + bookingId + " by " + extendMinutes + " minutes";
        int payloadLen = MessageFormat.getStringEncodedLength(text);
        byte[] response = new byte[14 + payloadLen];
        int offset = 0;

        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_RESPONSE, MessageFormat.OP_EXTEND, header.clientId, header.requestId, payloadLen);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, text);

        return response;
    }
    
    /**
     * 创建监测响应
     */
    private byte[] createMonitorResponse(MessageFormat.MessageHeader header, String facilityName, long duration) {
        int size = 14 + MessageFormat.getStringEncodedLength(facilityName) + 4;
        byte[] response = new byte[size];
        int offset = 0;
        
        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_RESPONSE, MessageFormat.OP_MONITOR, header.clientId, header.requestId, size - 14);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, facilityName);
        offset = MessageFormat.encodeUInt32(response, offset, (int) duration);
        
        return response;
    }
    
    /**
     * 创建错误响应
     */
    private byte[] createErrorResponse(MessageFormat.MessageHeader header, String errorMessage) {
        int size = 14 + MessageFormat.getStringEncodedLength(errorMessage);
        byte[] response = new byte[size];
        int offset = 0;
        
        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_ERROR, (byte) 0, header != null ? header.clientId : 0, 
            header != null ? header.requestId : 0, size - 14);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, errorMessage);
        
        return response;
    }
}



