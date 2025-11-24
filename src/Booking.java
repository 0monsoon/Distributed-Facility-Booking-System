import java.util.concurrent.atomic.AtomicInteger;

/**
 * 预订类，表示一个设施预订
 */
public class Booking {
    private static final AtomicInteger idGenerator = new AtomicInteger(1);
    
    private int id;
    private int clientId;
    private String facilityName;
    private int day; // 0=Monday, 1=Tuesday, ..., 6=Sunday
    private int startHour;
    private int startMinute;
    private int endHour;
    private int endMinute;
    private long createTime;
    
    public Booking(int clientId, String facilityName, int day, 
                   int startHour, int startMinute, int endHour, int endMinute) {
        this.id = idGenerator.getAndIncrement();
        this.clientId = clientId;
        this.facilityName = facilityName;
        this.day = day;
        this.startHour = startHour;
        this.startMinute = startMinute;
        this.endHour = endHour;
        this.endMinute = endMinute;
        this.createTime = System.currentTimeMillis();
    }
    
    /**
     * 检查是否与指定时间段重叠
     */
    public boolean overlaps(int startH, int startM, int endH, int endM) {
        int thisStart = startHour * 60 + startMinute;
        int thisEnd = endHour * 60 + endMinute;
        int otherStart = startH * 60 + startM;
        int otherEnd = endH * 60 + endM;
        
        return !(thisEnd <= otherStart || otherEnd <= thisStart);
    }
    
    /**
     * 更新预订时间
     */
    public void updateTime(int newStartHour, int newStartMinute, int newEndHour, int newEndMinute) {
        this.startHour = newStartHour;
        this.startMinute = newStartMinute;
        this.endHour = newEndHour;
        this.endMinute = newEndMinute;
    }
    
    /**
     * 应用时间偏移
     */
    public void applyTimeOffset(int offsetMinutes) {
        int startTime = startHour * 60 + startMinute + offsetMinutes;
        int endTime = endHour * 60 + endMinute + offsetMinutes;
        
        // 处理跨天情况
        if (startTime < 0) {
            startTime += 24 * 60;
            day = (day - 1 + 7) % 7;
        } else if (startTime >= 24 * 60) {
            startTime -= 24 * 60;
            day = (day + 1) % 7;
        }
        
        if (endTime < 0) {
            endTime += 24 * 60;
        } else if (endTime >= 24 * 60) {
            endTime -= 24 * 60;
        }
        
        this.startHour = startTime / 60;
        this.startMinute = startTime % 60;
        this.endHour = endTime / 60;
        this.endMinute = endTime % 60;
    }
    
    // Getters
    public int getId() { return id; }
    public int getClientId() { return clientId; }
    public String getFacilityName() { return facilityName; }
    public int getDay() { return day; }
    public int getStartHour() { return startHour; }
    public int getStartMinute() { return startMinute; }
    public int getEndHour() { return endHour; }
    public int getEndMinute() { return endMinute; }
    public long getCreateTime() { return createTime; }
    
    /**
     * 获取预订时长（分钟）
     */
    public int getDuration() {
        int startTime = startHour * 60 + startMinute;
        int endTime = endHour * 60 + endMinute;
        return endTime - startTime;
    }
    
    /**
     * 获取日期名称
     */
    public String getDayName() {
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        return days[day];
    }
    
    @Override
    public String toString() {
        return String.format("Booking{id=%d, client=%d, facility=%s, day=%s, time=%02d:%02d-%02d:%02d}",
                           id, clientId, facilityName, getDayName(), 
                           startHour, startMinute, endHour, endMinute);
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Booking booking = (Booking) obj;
        return id == booking.id;
    }
    
    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}



