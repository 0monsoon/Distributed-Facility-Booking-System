import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 调用语义管理器
 * 支持至少一次(at-least-once)和至多一次(at-most-once)调用语义
 */
public class CallSemantics {
    
    public enum SemanticsType {
        AT_LEAST_ONCE,  // 至少一次
        AT_MOST_ONCE    // 至多一次
    }
    
    private SemanticsType semanticsType;
    private Map<String, RequestRecord> requestHistory;
    private ScheduledExecutorService scheduler;
    private long timeoutMs;
    
    public CallSemantics(SemanticsType semanticsType, long timeoutMs) {
        this.semanticsType = semanticsType;
        this.timeoutMs = timeoutMs;
        this.requestHistory = new ConcurrentHashMap<>();
        this.scheduler = Executors.newScheduledThreadPool(1);
        
        // 启动清理过期记录的任务
        startCleanupTask();
    }
    
    /**
     * 请求记录类
     */
    public static class RequestRecord {
        private int clientId;
        private int requestId;
        private long timestamp;
        private byte[] response;
        private boolean processed;
        
        public RequestRecord(int clientId, int requestId, byte[] response) {
            this.clientId = clientId;
            this.requestId = requestId;
            this.timestamp = System.currentTimeMillis();
            this.response = response;
            this.processed = true;
        }
        
        public boolean isExpired(long timeoutMs) {
            return System.currentTimeMillis() - timestamp > timeoutMs;
        }
        
        // Getters
        public int getClientId() { return clientId; }
        public int getRequestId() { return requestId; }
        public long getTimestamp() { return timestamp; }
        public byte[] getResponse() { return response; }
        public boolean isProcessed() { return processed; }
    }
    
    /**
     * 处理请求
     */
    public ProcessResult processRequest(int clientId, int requestId, byte[] requestData, 
                                      RequestProcessor processor) {
        String requestKey = getRequestKey(clientId, requestId);
        
        // 检查是否为重复请求
        RequestRecord existingRecord = requestHistory.get(requestKey);
        if (existingRecord != null) {
            if (existingRecord.isExpired(timeoutMs)) {
                // 记录已过期，移除
                requestHistory.remove(requestKey);
            } else {
                // 重复请求 - 根据语义类型处理
                if (semanticsType == SemanticsType.AT_LEAST_ONCE) {
                    // 至少一次语义：重新处理请求（可能产生重复结果）
                    System.out.println("Duplicate request detected (at-least-once): Client=" + existingRecord.getClientId() + 
                                     ", RequestId=" + existingRecord.getRequestId() + " - Reprocessing");
                    // 重新执行操作
                    try {
                        byte[] response = processor.processRequest(requestData);
                        return new ProcessResult(response, false);
                    } catch (Exception e) {
                        System.err.println("Error reprocessing request: " + e.getMessage());
                        return new ProcessResult(createErrorResponse(existingRecord.getClientId(), existingRecord.getRequestId(), "Reprocessing error"), true);
                    }
                } else {
                    // 至多一次语义：返回缓存的响应（不重新执行）
                    System.out.println("Duplicate request detected (at-most-once): Client=" + existingRecord.getClientId() + 
                                     ", RequestId=" + existingRecord.getRequestId() + " - Returning cached response");
                    return new ProcessResult(existingRecord.getResponse(), false);
                }
            }
        }
        
        // 处理新请求
        try {
            byte[] response = processor.processRequest(requestData);
            
            // 两种语义都记录请求历史，区别在于重复请求时的处理方式
            requestHistory.put(requestKey, new RequestRecord(clientId, requestId, response));
            return new ProcessResult(response, false);
            
        } catch (Exception e) {
            System.err.println("Error processing request: " + e.getMessage());
            return new ProcessResult(createErrorResponse(clientId, requestId, "Processing error"), true);
        }
    }
    
    /**
     * 模拟消息丢失
     */
    public boolean shouldDropMessage(double dropProbability) {
        return Math.random() < dropProbability;
    }
    
    /**
     * 获取请求键
     */
    private String getRequestKey(int clientId, int requestId) {
        return clientId + ":" + requestId;
    }
    
    /**
     * 创建错误响应
     */
    private byte[] createErrorResponse(int clientId, int requestId, String errorMessage) {
        int size = 14 + MessageFormat.getStringEncodedLength(errorMessage);
        byte[] response = new byte[size];
        int offset = 0;
        
        MessageFormat.MessageHeader responseHeader = new MessageFormat.MessageHeader(
            MessageFormat.MSG_ERROR, (byte) 0, clientId, requestId, size - 14);
        offset = MessageFormat.encodeHeader(response, responseHeader);
        offset = MessageFormat.encodeString(response, offset, errorMessage);
        
        return response;
    }
    
    /**
     * 启动清理过期记录的任务
     */
    private void startCleanupTask() {
        scheduler.scheduleAtFixedRate(() -> {
            long currentTime = System.currentTimeMillis();
            requestHistory.entrySet().removeIf(entry -> 
                entry.getValue().isExpired(timeoutMs));
        }, timeoutMs / 2, timeoutMs / 2, TimeUnit.MILLISECONDS);
    }
    
    /**
     * 获取统计信息
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("semanticsType", semanticsType.toString());
        stats.put("timeoutMs", timeoutMs);
        stats.put("activeRequests", requestHistory.size());
        
        // 计算过期记录数量
        long currentTime = System.currentTimeMillis();
        long expiredCount = requestHistory.values().stream()
            .mapToLong(record -> record.isExpired(timeoutMs) ? 1 : 0)
            .sum();
        stats.put("expiredRequests", expiredCount);
        
        return stats;
    }
    
    /**
     * 关闭语义管理器
     */
    public void shutdown() {
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * 处理结果类
     */
    public static class ProcessResult {
        private byte[] response;
        private boolean isError;
        
        public ProcessResult(byte[] response, boolean isError) {
            this.response = response;
            this.isError = isError;
        }
        
        public byte[] getResponse() { return response; }
        public boolean isError() { return isError; }
    }
    
    /**
     * 请求处理器接口
     */
    public interface RequestProcessor {
        byte[] processRequest(byte[] requestData) throws Exception;
    }
    
    /**
     * 主方法 - 测试调用语义
     */
    public static void main(String[] args) {
        testSemantics();
    }
    
    /**
     * 测试调用语义的辅助方法
     */
    public static void testSemantics() {
        System.out.println("=== Testing Call Semantics ===");
        
        // 测试至少一次语义
        System.out.println("\n--- Testing At-Least-Once Semantics ---");
        CallSemantics atLeastOnce = new CallSemantics(SemanticsType.AT_LEAST_ONCE, 5000);
        
        // 模拟请求处理器
        RequestProcessor processor = requestData -> {
            System.out.println("Processing request (non-idempotent operation)");
            return "Response".getBytes();
        };
        
        // 第一次请求
        ProcessResult result1 = atLeastOnce.processRequest(1, 100, "request".getBytes(), processor);
        System.out.println("First request result: " + new String(result1.getResponse()));
        
        // 重复请求
        ProcessResult result2 = atLeastOnce.processRequest(1, 100, "request".getBytes(), processor);
        System.out.println("Duplicate request result: " + new String(result2.getResponse()));
        
        // 测试至多一次语义
        System.out.println("\n--- Testing At-Most-Once Semantics ---");
        CallSemantics atMostOnce = new CallSemantics(SemanticsType.AT_MOST_ONCE, 5000);
        
        // 第一次请求
        ProcessResult result3 = atMostOnce.processRequest(2, 200, "request".getBytes(), processor);
        System.out.println("First request result: " + new String(result3.getResponse()));
        
        // 重复请求
        ProcessResult result4 = atMostOnce.processRequest(2, 200, "request".getBytes(), processor);
        System.out.println("Duplicate request result: " + new String(result4.getResponse()));
        
        atLeastOnce.shutdown();
        atMostOnce.shutdown();
    }
}



