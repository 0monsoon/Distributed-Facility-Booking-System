import java.io.IOException;
import java.net.*;
import java.util.Scanner;

/**
 * 简单的测试客户端
 * 用于测试服务器功能
 */
public class TestClient {
    private DatagramSocket clientSocket;
    private InetAddress serverAddress;
    private int serverPort;
    private int clientId;
    private int requestId;
    
    public TestClient(String serverHost, int serverPort) throws IOException {
        this.clientSocket = new DatagramSocket();
        this.serverAddress = InetAddress.getByName(serverHost);
        this.serverPort = serverPort;
        this.clientId = (int) (Math.random() * 10000);
        this.requestId = 1;
        
        System.out.println("Client initialized:");
        System.out.println("  Client ID: " + clientId);
        System.out.println("  Server: " + serverHost + ":" + serverPort);
        System.out.println("  Local port: " + clientSocket.getLocalPort());
    }
    
    /**
     * 发送查询请求
     */
    public void queryFacility(String facilityName) {
        try {
            // 构建请求载荷
            byte[] payload = buildQueryPayload(facilityName);
            
            // 构建消息
            byte[] message = buildMessage(MessageFormat.MSG_REQUEST, MessageFormat.OP_QUERY, payload);
            
            // 发送请求
            sendRequest(message);
            
        } catch (Exception e) {
            System.err.println("Error querying facility: " + e.getMessage());
        }
    }
    
    /**
     * 发送预订请求
     */
    public void bookFacility(String facilityName, int day, int startHour, int startMinute, 
                           int endHour, int endMinute) {
        try {
            // 构建请求载荷
            byte[] payload = buildBookPayload(facilityName, day, startHour, startMinute, endHour, endMinute);
            
            // 构建消息
            byte[] message = buildMessage(MessageFormat.MSG_REQUEST, MessageFormat.OP_BOOK, payload);
            
            // 发送请求
            sendRequest(message);
            
        } catch (Exception e) {
            System.err.println("Error booking facility: " + e.getMessage());
        }
    }
    
    /**
     * 发送取消预订请求
     */
    public void cancelBooking(int bookingId) {
        try {
            // 构建请求载荷
            byte[] payload = buildCancelPayload(bookingId);
            
            // 构建消息
            byte[] message = buildMessage(MessageFormat.MSG_REQUEST, MessageFormat.OP_CANCEL, payload);
            
            // 发送请求
            sendRequest(message);
            
        } catch (Exception e) {
            System.err.println("Error canceling booking: " + e.getMessage());
        }
    }
    
    /**
     * 发送延长预订请求
     */
    public void extendBooking(int bookingId, int extendMinutes) {
        try {
            // 构建请求载荷
            byte[] payload = buildExtendPayload(bookingId, extendMinutes);
            
            // 构建消息
            byte[] message = buildMessage(MessageFormat.MSG_REQUEST, MessageFormat.OP_EXTEND, payload);
            
            // 发送请求
            sendRequest(message);
            
        } catch (Exception e) {
            System.err.println("Error extending booking: " + e.getMessage());
        }
    }
    
    /**
     * 发送监测请求
     */
    public void monitorFacility(String facilityName, long durationMs) {
        try {
            // 构建请求载荷
            byte[] payload = buildMonitorPayload(facilityName, durationMs);
            
            // 构建消息
            byte[] message = buildMessage(MessageFormat.MSG_REQUEST, MessageFormat.OP_MONITOR, payload);
            
            // 发送请求
            sendRequest(message);
            
        } catch (Exception e) {
            System.err.println("Error monitoring facility: " + e.getMessage());
        }
    }
    
    /**
     * 构建查询请求载荷
     */
    private byte[] buildQueryPayload(String facilityName) {
        int size = MessageFormat.getStringEncodedLength(facilityName) + 4; // 设施名称 + 日期数量
        byte[] payload = new byte[size];
        int offset = 0;
        
        offset = MessageFormat.encodeString(payload, offset, facilityName);
        offset = MessageFormat.encodeUInt32(payload, offset, 0); // 查询所有日期
        
        return payload;
    }
    
    /**
     * 构建预订请求载荷
     */
    private byte[] buildBookPayload(String facilityName, int day, int startHour, int startMinute, 
                                  int endHour, int endMinute) {
        int size = MessageFormat.getStringEncodedLength(facilityName) + 6; // 设施名称 + 时间信息
        byte[] payload = new byte[size];
        int offset = 0;
        
        offset = MessageFormat.encodeString(payload, offset, facilityName);
        offset = MessageFormat.encodeTime(payload, offset, day, startHour, startMinute);
        offset = MessageFormat.encodeTime(payload, offset, 0, endHour, endMinute); // day字段忽略
        
        return payload;
    }
    
    /**
     * 构建取消请求载荷
     */
    private byte[] buildCancelPayload(int bookingId) {
        byte[] payload = new byte[4];
        MessageFormat.encodeUInt32(payload, 0, bookingId);
        return payload;
    }
    
    /**
     * 构建延长请求载荷
     */
    private byte[] buildExtendPayload(int bookingId, int extendMinutes) {
        byte[] payload = new byte[8];
        int offset = 0;
        offset = MessageFormat.encodeUInt32(payload, offset, bookingId);
        offset = MessageFormat.encodeUInt32(payload, offset, extendMinutes);
        return payload;
    }
    
    /**
     * 构建监测请求载荷
     */
    private byte[] buildMonitorPayload(String facilityName, long durationMs) {
        int size = MessageFormat.getStringEncodedLength(facilityName) + 4;
        byte[] payload = new byte[size];
        int offset = 0;
        
        offset = MessageFormat.encodeString(payload, offset, facilityName);
        offset = MessageFormat.encodeUInt32(payload, offset, (int) durationMs);
        
        return payload;
    }
    
    /**
     * 构建完整消息
     */
    private byte[] buildMessage(byte msgType, byte opCode, byte[] payload) {
        int size = 14 + payload.length; // 消息头 + 载荷
        byte[] message = new byte[size];
        int offset = 0;
        
        // 编码消息头
        MessageFormat.MessageHeader header = new MessageFormat.MessageHeader(
            msgType, opCode, clientId, requestId++, payload.length);
        offset = MessageFormat.encodeHeader(message, header);
        
        // 复制载荷
        System.arraycopy(payload, 0, message, offset, payload.length);
        
        return message;
    }
    
    /**
     * 发送请求并接收响应
     */
    private void sendRequest(byte[] requestData) {
        try {
            // 发送请求
            DatagramPacket requestPacket = new DatagramPacket(
                requestData, requestData.length, serverAddress, serverPort);
            clientSocket.send(requestPacket);
            
            System.out.println("Request sent (size: " + requestData.length + " bytes)");
            
            // 接收响应
            byte[] responseBuffer = new byte[4096];
            DatagramPacket responsePacket = new DatagramPacket(responseBuffer, responseBuffer.length);
            clientSocket.receive(responsePacket);
            
            // 解析响应
            parseResponse(responsePacket.getData(), responsePacket.getLength());
            
        } catch (IOException e) {
            System.err.println("Error sending/receiving request: " + e.getMessage());
        }
    }
    
    /**
     * 解析响应
     */
    private void parseResponse(byte[] responseData, int length) {
        try {
            MessageFormat.MessageHeader header = MessageFormat.decodeHeader(responseData, length);
            
            System.out.println("Response received:");
            System.out.println("  Message Type: " + header.msgType);
            System.out.println("  Op Code: " + String.format("0x%02X", header.opCode));
            System.out.println("  Client ID: " + header.clientId);
            System.out.println("  Request ID: " + header.requestId);
            
            if (header.msgType == MessageFormat.MSG_ERROR) {
                String errorMessage = MessageFormat.getString(responseData, 14);
                System.out.println("  Error: " + errorMessage);
            } else {
                System.out.println("  Success");
                // 根据操作码解析具体响应内容
                parseResponsePayload(header, responseData);
            }
            
        } catch (Exception e) {
            System.err.println("Error parsing response: " + e.getMessage());
        }
    }
    
    /**
     * 解析响应载荷
     */
    private void parseResponsePayload(MessageFormat.MessageHeader header, byte[] responseData) {
        try {
            switch (header.opCode) {
                case MessageFormat.OP_QUERY:
                    parseQueryResponse(responseData);
                    break;
                case MessageFormat.OP_BOOK:
                    parseBookResponse(responseData);
                    break;
                case MessageFormat.OP_CANCEL:
                    parseCancelResponse(responseData);
                    break;
                case MessageFormat.OP_EXTEND:
                    parseExtendResponse(responseData);
                    break;
                case MessageFormat.OP_MONITOR:
                    parseMonitorResponse(responseData);
                    break;
            }
        } catch (Exception e) {
            System.err.println("Error parsing response payload: " + e.getMessage());
        }
    }
    
    private void parseQueryResponse(byte[] responseData) {
        int offset = 14;
        String facilityName = MessageFormat.getString(responseData, offset);
        offset = MessageFormat.decodeString(responseData, offset, responseData.length);
        
        int dayCount = MessageFormat.decodeUInt32(responseData, offset);
        offset += 4;
        
        System.out.println("  Facility: " + facilityName);
        System.out.println("  Available days: " + dayCount);
        
        for (int i = 0; i < dayCount; i++) {
            String dayName = MessageFormat.getString(responseData, offset);
            offset = MessageFormat.decodeString(responseData, offset, responseData.length);
            
            int slotCount = MessageFormat.decodeUInt32(responseData, offset);
            offset += 4;
            
            System.out.println("    " + dayName + ": " + slotCount + " available slots");
            
            for (int j = 0; j < slotCount; j++) {
                int[] timeInfo = MessageFormat.decodeTime(responseData, offset);
                offset += 3;
                System.out.println("      " + String.format("%02d:%02d-%02d:%02d", 
                    timeInfo[0], timeInfo[1], timeInfo[2], timeInfo[3]));
            }
        }
    }
    
    private void parseBookResponse(byte[] responseData) {
        int bookingId = MessageFormat.decodeUInt32(responseData, 14);
        System.out.println("  Booking ID: " + bookingId);
    }
    
    private void parseCancelResponse(byte[] responseData) {
        int bookingId = MessageFormat.decodeUInt32(responseData, 14);
        System.out.println("  Canceled Booking ID: " + bookingId);
    }
    
    private void parseExtendResponse(byte[] responseData) {
        int bookingId = MessageFormat.decodeUInt32(responseData, 14);
        int extendMinutes = MessageFormat.decodeUInt32(responseData, 18);
        System.out.println("  Extended Booking ID: " + bookingId + " by " + extendMinutes + " minutes");
    }
    
    private void parseMonitorResponse(byte[] responseData) {
        int offset = 14;
        String facilityName = MessageFormat.getString(responseData, offset);
        offset = MessageFormat.decodeString(responseData, offset, responseData.length);
        long duration = MessageFormat.decodeUInt32(responseData, offset) & 0xFFFFFFFFL;
        
        System.out.println("  Monitoring facility: " + facilityName + " for " + duration + "ms");
    }
    
    /**
     * 关闭客户端
     */
    public void close() {
        if (clientSocket != null && !clientSocket.isClosed()) {
            clientSocket.close();
        }
    }
    
    /**
     * 主方法 - 简单的交互式测试
     */
    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("Usage: java TestClient <server_host> <server_port>");
            System.out.println("Example: java TestClient localhost 8888");
            return;
        }
        
        try {
            String serverHost = args[0];
            int serverPort = Integer.parseInt(args[1]);
            
            TestClient client = new TestClient(serverHost, serverPort);
            
            Scanner scanner = new Scanner(System.in);
            System.out.println("\nAvailable commands:");
            System.out.println("  query <facility_name>");
            System.out.println("  book <facility_name> <day> <start_hour> <start_minute> <end_hour> <end_minute>");
            System.out.println("  cancel <booking_id>");
            System.out.println("  extend <booking_id> <extend_minutes>");
            System.out.println("  monitor <facility_name> <duration_ms>");
            System.out.println("  quit");
            System.out.println();
            
            while (true) {
                System.out.print("> ");
                String line = scanner.nextLine().trim();
                
                if (line.equals("quit")) {
                    break;
                }
                
                String[] parts = line.split("\\s+");
                if (parts.length == 0) continue;
                
                try {
                    switch (parts[0]) {
                        case "query":
                            if (parts.length >= 2) {
                                client.queryFacility(parts[1]);
                            } else {
                                System.out.println("Usage: query <facility_name>");
                            }
                            break;
                        case "book":
                            if (parts.length >= 7) {
                                client.bookFacility(parts[1], Integer.parseInt(parts[2]),
                                    Integer.parseInt(parts[3]), Integer.parseInt(parts[4]),
                                    Integer.parseInt(parts[5]), Integer.parseInt(parts[6]));
                            } else {
                                System.out.println("Usage: book <facility_name> <day> <start_hour> <start_minute> <end_hour> <end_minute>");
                            }
                            break;
                        case "cancel":
                            if (parts.length >= 2) {
                                client.cancelBooking(Integer.parseInt(parts[1]));
                            } else {
                                System.out.println("Usage: cancel <booking_id>");
                            }
                            break;
                        case "extend":
                            if (parts.length >= 3) {
                                client.extendBooking(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                            } else {
                                System.out.println("Usage: extend <booking_id> <extend_minutes>");
                            }
                            break;
                        case "monitor":
                            if (parts.length >= 3) {
                                client.monitorFacility(parts[1], Long.parseLong(parts[2]));
                            } else {
                                System.out.println("Usage: monitor <facility_name> <duration_ms>");
                            }
                            break;
                        default:
                            System.out.println("Unknown command: " + parts[0]);
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Invalid number format");
                } catch (Exception e) {
                    System.out.println("Error: " + e.getMessage());
                }
                
                System.out.println();
            }
            
            client.close();
            scanner.close();
            
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}



