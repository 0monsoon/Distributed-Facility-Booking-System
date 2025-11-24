import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 分布式设施预订系统服务器
 * 使用UDP套接字实现客户端-服务器通信
 */
public class FacilityBookingServer {
    private static final int DEFAULT_PORT = 8888;
    private static final int BUFFER_SIZE = 4096;
    private static final double DEFAULT_DROP_PROBABILITY = 0.0; // 默认不丢包
    
    private DatagramSocket serverSocket;
    private FacilityManager facilityManager;
    private CallbackManager callbackManager;
    private RequestHandler requestHandler;
    private CallSemantics callSemantics;
    private boolean running;
    private double dropProbability;
    
    public FacilityBookingServer(int port, CallSemantics.SemanticsType semanticsType, 
                                long timeoutMs, double dropProbability) throws SocketException {
        this.serverSocket = new DatagramSocket(port);
        this.facilityManager = new FacilityManager();
        this.callbackManager = new CallbackManager(facilityManager);
        // 将发送能力注入给回调管理器，以便发送OP_CALLBACK消息
        this.callbackManager.setSender((data, addr, targetPort) -> {
            try {
                DatagramPacket p = new DatagramPacket(data, data.length, addr, targetPort);
                serverSocket.send(p);
            } catch (IOException e) {
                System.err.println("Error sending callback: " + e.getMessage());
            }
        });
        this.requestHandler = new RequestHandler(facilityManager, callbackManager);
        this.callSemantics = new CallSemantics(semanticsType, timeoutMs);
        this.dropProbability = dropProbability;
        this.running = false;
        
        // 启动回调管理器的清理任务
        callbackManager.startCleanupTask();
        
        System.out.println("Server initialized:");
        System.out.println("  Port: " + port);
        System.out.println("  Semantics: " + semanticsType);
        System.out.println("  Timeout: " + timeoutMs + "ms");
        System.out.println("  Drop Probability: " + (dropProbability * 100) + "%");
    }
    
    /**
     * 启动服务器
     */
    public void start() {
        running = true;
        System.out.println("Server started on port " + serverSocket.getLocalPort());
        System.out.println("Waiting for client requests...");
        
        byte[] buffer = new byte[BUFFER_SIZE];
        
        while (running) {
            try {
                // 接收数据包
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                serverSocket.receive(packet);
                
                // 获取客户端信息
                InetAddress clientAddress = packet.getAddress();
                int clientPort = packet.getPort();
                
                // 模拟消息丢失
                if (callSemantics.shouldDropMessage(dropProbability)) {
                    System.out.println("Simulated message drop from " + clientAddress + ":" + clientPort);
                    continue;
                }
                
                // 处理请求
                processRequest(packet.getData(), packet.getLength(), clientAddress, clientPort);
                
            } catch (IOException e) {
                if (running) {
                    System.err.println("Error receiving packet: " + e.getMessage());
                }
            }
        }
    }
    
    /**
     * 处理客户端请求
     */
    private void processRequest(byte[] requestData, int length, InetAddress clientAddress, int clientPort) {
        try {
            // 解析消息头获取客户端ID和请求ID
            MessageFormat.MessageHeader header = MessageFormat.decodeHeader(requestData, length);
            
            // 使用调用语义处理请求
            CallSemantics.ProcessResult result = callSemantics.processRequest(
                header.clientId, header.requestId, requestData, 
                requestData1 -> requestHandler.handleRequest(requestData1, clientAddress, clientPort)
            );
            
            // 发送响应
            if (result.getResponse() != null) {
                sendResponse(result.getResponse(), clientAddress, clientPort);
            }
            
        } catch (Exception e) {
            System.err.println("Error processing request: " + e.getMessage());
            e.printStackTrace();
            
            // 发送错误响应
            try {
                byte[] errorResponse = createErrorResponse(clientAddress, clientPort, "Server error");
                sendResponse(errorResponse, clientAddress, clientPort);
            } catch (Exception ex) {
                System.err.println("Failed to send error response: " + ex.getMessage());
            }
        }
    }
    
    /**
     * 发送响应给客户端
     */
    private void sendResponse(byte[] responseData, InetAddress clientAddress, int clientPort) {
        try {
            // 模拟响应丢失
            if (callSemantics.shouldDropMessage(dropProbability)) {
                System.out.println("Simulated response drop to " + clientAddress + ":" + clientPort);
                return;
            }
            
            DatagramPacket responsePacket = new DatagramPacket(
                responseData, responseData.length, clientAddress, clientPort);
            serverSocket.send(responsePacket);
            
            System.out.println("Response sent to " + clientAddress + ":" + clientPort + 
                             " (size: " + responseData.length + " bytes)");
            
        } catch (IOException e) {
            System.err.println("Error sending response: " + e.getMessage());
        }
    }
    
    /**
     * 创建错误响应
     */
    private byte[] createErrorResponse(InetAddress clientAddress, int clientPort, String errorMessage) {
        int size = 14 + MessageFormat.getStringEncodedLength(errorMessage);
        byte[] response = new byte[size];
        int offset = 0;
        
        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_ERROR, (byte) 0, 0, 0, size - 14);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, errorMessage);
        
        return response;
    }
    
    /**
     * 停止服务器
     */
    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
        callSemantics.shutdown();
        callbackManager.shutdown();
        System.out.println("Server stopped");
    }
    
    /**
     * 获取服务器统计信息
     */
    public void printStats() {
        System.out.println("\n=== Server Statistics ===");
        System.out.println("Facility Manager Stats:");
        Map<String, Object> facilityStats = facilityManager.getFacilityStats();
        for (Map.Entry<String, Object> entry : facilityStats.entrySet()) {
            System.out.println("  " + entry.getKey() + ": " + entry.getValue());
        }
        
        System.out.println("\nCallback Manager Stats:");
        Map<String, Object> callbackStats = callbackManager.getMonitorStats();
        for (Map.Entry<String, Object> entry : callbackStats.entrySet()) {
            System.out.println("  " + entry.getKey() + ": " + entry.getValue());
        }
        
        System.out.println("\nCall Semantics Stats:");
        Map<String, Object> semanticsStats = callSemantics.getStats();
        for (Map.Entry<String, Object> entry : semanticsStats.entrySet()) {
            System.out.println("  " + entry.getKey() + ": " + entry.getValue());
        }
    }
    
    /**
     * 主方法
     */
    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        CallSemantics.SemanticsType semanticsType = CallSemantics.SemanticsType.AT_MOST_ONCE;
        long timeoutMs = 30000; // 30秒超时
        double dropProbability = DEFAULT_DROP_PROBABILITY;
        
        // 解析命令行参数
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-p":
                case "--port":
                    if (i + 1 < args.length) {
                        port = Integer.parseInt(args[++i]);
                    }
                    break;
                case "-s":
                case "--semantics":
                    if (i + 1 < args.length) {
                        String semantics = args[++i].toLowerCase();
                        if ("at-least-once".equals(semantics) || "atleastonce".equals(semantics)) {
                            semanticsType = CallSemantics.SemanticsType.AT_LEAST_ONCE;
                        } else if ("at-most-once".equals(semantics) || "atmostonce".equals(semantics)) {
                            semanticsType = CallSemantics.SemanticsType.AT_MOST_ONCE;
                        }
                    }
                    break;
                case "-t":
                case "--timeout":
                    if (i + 1 < args.length) {
                        timeoutMs = Long.parseLong(args[++i]);
                    }
                    break;
                case "-d":
                case "--drop":
                    if (i + 1 < args.length) {
                        dropProbability = Double.parseDouble(args[++i]);
                    }
                    break;
                case "-h":
                case "--help":
                    printUsage();
                    return;
            }
        }
        
        try {
            FacilityBookingServer server = new FacilityBookingServer(port, semanticsType, timeoutMs, dropProbability);
            
            // 添加关闭钩子
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\nShutting down server...");
                server.stop();
            }));
            
            // 启动服务器
            server.start();
            
        } catch (SocketException e) {
            System.err.println("Failed to start server: " + e.getMessage());
            System.exit(1);
        }
    }
    
    /**
     * 打印使用说明
     */
    private static void printUsage() {
        System.out.println("Facility Booking Server");
        System.out.println("Usage: java FacilityBookingServer [options]");
        System.out.println("Options:");
        System.out.println("  -p, --port <port>        Server port (default: 8888)");
        System.out.println("  -s, --semantics <type>   Call semantics: at-least-once or at-most-once (default: at-most-once)");
        System.out.println("  -t, --timeout <ms>       Request timeout in milliseconds (default: 30000)");
        System.out.println("  -d, --drop <probability> Message drop probability 0.0-1.0 (default: 0.0)");
        System.out.println("  -h, --help               Show this help message");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  java FacilityBookingServer");
        System.out.println("  java FacilityBookingServer -p 9999 -s at-least-once");
        System.out.println("  java FacilityBookingServer -d 0.1 -t 10000");
    }
}
