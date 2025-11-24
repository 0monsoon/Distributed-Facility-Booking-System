import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 回调监测管理器
 * 负责管理客户端的监测注册和回调通知
 */
public class CallbackManager {
    private Map<String, List<MonitorRegistration>> facilityMonitors;
    private ScheduledExecutorService scheduler;
    private FacilityManager facilityManager;
    private Sender sender;
    
    public CallbackManager(FacilityManager facilityManager) {
        this.facilityMonitors = new ConcurrentHashMap<>();
        this.scheduler = Executors.newScheduledThreadPool(2);
        this.facilityManager = facilityManager;
    }

    /**
     * 注入用于发送UDP数据的发送器，由服务器提供
     */
    public void setSender(Sender sender) {
        this.sender = sender;
    }

    /** 用于通过UDP发送数据的接口 */
    public interface Sender {
        void send(byte[] data, InetAddress address, int port);
    }
    
    /**
     * 监测注册类
     */
    public static class MonitorRegistration {
        private int clientId;
        private InetAddress clientAddress;
        private int clientPort;
        private long startTime;
        private long duration; // 监测持续时间（毫秒）
        private String facilityName;
        
        public MonitorRegistration(int clientId, InetAddress clientAddress, int clientPort, 
                                 long duration, String facilityName) {
            this.clientId = clientId;
            this.clientAddress = clientAddress;
            this.clientPort = clientPort;
            this.startTime = System.currentTimeMillis();
            this.duration = duration;
            this.facilityName = facilityName;
        }
        
        public boolean isExpired() {
            return System.currentTimeMillis() - startTime > duration;
        }
        
        public long getRemainingTime() {
            return Math.max(0, duration - (System.currentTimeMillis() - startTime));
        }
        
        // Getters
        public int getClientId() { return clientId; }
        public InetAddress getClientAddress() { return clientAddress; }
        public int getClientPort() { return clientPort; }
        public long getStartTime() { return startTime; }
        public long getDuration() { return duration; }
        public String getFacilityName() { return facilityName; }
        
        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;
            MonitorRegistration that = (MonitorRegistration) obj;
            return clientId == that.clientId && 
                   Objects.equals(clientAddress, that.clientAddress) && 
                   clientPort == that.clientPort &&
                   Objects.equals(facilityName, that.facilityName);
        }
        
        @Override
        public int hashCode() {
            return Objects.hash(clientId, clientAddress, clientPort, facilityName);
        }
    }
    
    /**
     * 注册监测
     */
    public boolean registerMonitor(int clientId, InetAddress clientAddress, int clientPort, 
                                  long durationMs, String facilityName) {
        if (!facilityManager.facilityExists(facilityName)) {
            return false; // 设施不存在
        }
        
        MonitorRegistration registration = new MonitorRegistration(
            clientId, clientAddress, clientPort, durationMs, facilityName);
        
        facilityMonitors.computeIfAbsent(facilityName, k -> new ArrayList<>()).add(registration);
        
        // 设置过期清理任务
        scheduler.schedule(() -> {
            removeExpiredRegistrations(facilityName);
        }, durationMs, TimeUnit.MILLISECONDS);
        
        System.out.println("Monitor registered: Client " + clientId + " monitoring " + facilityName + 
                          " for " + durationMs + "ms");
        
        return true;
    }
    
    /**
     * 取消监测注册
     */
    public boolean unregisterMonitor(int clientId, InetAddress clientAddress, int clientPort, String facilityName) {
        List<MonitorRegistration> monitors = facilityMonitors.get(facilityName);
        if (monitors == null) {
            return false;
        }
        
        boolean removed = monitors.removeIf(reg -> 
            reg.getClientId() == clientId && 
            reg.getClientAddress().equals(clientAddress) && 
            reg.getClientPort() == clientPort);
        
        if (monitors.isEmpty()) {
            facilityMonitors.remove(facilityName);
        }
        
        if (removed) {
            System.out.println("Monitor unregistered: Client " + clientId + " stopped monitoring " + facilityName);
        }
        
        return removed;
    }
    
    /**
     * 通知所有监测该设施的客户端
     */
    public void notifyFacilityChange(String facilityName) {
        List<MonitorRegistration> monitors = facilityMonitors.get(facilityName);
        if (monitors == null || monitors.isEmpty()) {
            return;
        }
        
        // 获取设施的最新可用性信息
        Map<String, List<Facility.TimeSlot>> availability = facilityManager.queryWeeklyAvailability(facilityName);
        if (availability == null) {
            return;
        }
        
        // 移除过期的注册
        monitors.removeIf(MonitorRegistration::isExpired);
        
        // 通知所有有效的监测客户端
        for (MonitorRegistration monitor : monitors) {
            if (!monitor.isExpired()) {
                // 构造可读的文本更新，作为回调消息负载（不加2字节长度前缀，便于Python客户端直接utf-8解码）
                StringBuilder sb = new StringBuilder();
                sb.append("[Update] ").append(facilityName).append(" weekly availability:\n");
                for (Map.Entry<String, List<Facility.TimeSlot>> e : availability.entrySet()) {
                    sb.append(e.getKey()).append(": ");
                    List<Facility.TimeSlot> slots = e.getValue();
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

                byte[] body = sb.toString().getBytes();

                // 构造带头部的回调消息（OP_CALLBACK）
                byte[] packet = new byte[14 + body.length];
                MessageFormat.MessageHeader hdr = new MessageFormat.MessageHeader(
                    MessageFormat.MSG_RESPONSE, MessageFormat.OP_CALLBACK,
                    monitor.getClientId(), 0, body.length);
                int off = MessageFormat.encodeHeader(packet, hdr);
                System.arraycopy(body, 0, packet, off, body.length);

                if (sender != null) {
                    sender.send(packet, monitor.getClientAddress(), monitor.getClientPort());
                }
                System.out.println("Sent callback to client " + monitor.getClientId() +
                                   " at " + monitor.getClientAddress() + ":" + monitor.getClientPort() +
                                   " for facility " + facilityName);
            }
        }
        
        // 如果所有注册都已过期，移除该设施的监测列表
        if (monitors.isEmpty()) {
            facilityMonitors.remove(facilityName);
        }
    }
    
    /**
     * 移除过期的注册
     */
    private void removeExpiredRegistrations(String facilityName) {
        List<MonitorRegistration> monitors = facilityMonitors.get(facilityName);
        if (monitors == null) {
            return;
        }
        
        monitors.removeIf(MonitorRegistration::isExpired);
        
        if (monitors.isEmpty()) {
            facilityMonitors.remove(facilityName);
            System.out.println("All monitors for facility " + facilityName + " have expired");
        }
    }
    
    /**
     * 获取指定设施的监测客户端列表
     */
    public List<MonitorRegistration> getMonitors(String facilityName) {
        List<MonitorRegistration> monitors = facilityMonitors.get(facilityName);
        if (monitors == null) {
            return new ArrayList<>();
        }
        
        // 移除过期的注册
        monitors.removeIf(MonitorRegistration::isExpired);
        
        return new ArrayList<>(monitors);
    }
    
    /**
     * 获取所有监测注册
     */
    public Map<String, List<MonitorRegistration>> getAllMonitors() {
        // 清理所有过期的注册
        facilityMonitors.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(MonitorRegistration::isExpired);
            return entry.getValue().isEmpty();
        });
        
        return new HashMap<>(facilityMonitors);
    }
    
    /**
     * 获取监测统计信息
     */
    public Map<String, Object> getMonitorStats() {
        Map<String, Object> stats = new HashMap<>();
        int totalMonitors = 0;
        Map<String, Integer> monitorsPerFacility = new HashMap<>();
        
        for (Map.Entry<String, List<MonitorRegistration>> entry : facilityMonitors.entrySet()) {
            List<MonitorRegistration> monitors = entry.getValue();
            monitors.removeIf(MonitorRegistration::isExpired);
            
            int count = monitors.size();
            monitorsPerFacility.put(entry.getKey(), count);
            totalMonitors += count;
        }
        
        stats.put("totalMonitors", totalMonitors);
        stats.put("monitorsPerFacility", monitorsPerFacility);
        stats.put("facilitiesBeingMonitored", facilityMonitors.size());
        
        return stats;
    }
    
    /**
     * 关闭回调管理器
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
     * 定期清理过期注册的任务
     */
    public void startCleanupTask() {
        scheduler.scheduleAtFixedRate(() -> {
            for (String facilityName : new HashSet<>(facilityMonitors.keySet())) {
                removeExpiredRegistrations(facilityName);
            }
        }, 30, 30, TimeUnit.SECONDS); // 每30秒清理一次
    }
}



