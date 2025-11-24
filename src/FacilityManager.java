import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 设施管理服务
 * 负责管理所有设施的信息和可用性
 */
public class FacilityManager {
    private Map<String, Facility> facilities;
    
    public FacilityManager() {
        this.facilities = new ConcurrentHashMap<>();
        initializeDefaultFacilities();
    }
    
    /**
     * 初始化默认设施
     */
    private void initializeDefaultFacilities() {
        // 添加一些默认设施
        addFacility("Conference Room A");
        addFacility("Conference Room B");
        addFacility("Lecture Hall 1");
        addFacility("Lecture Hall 2");
        addFacility("Meeting Room 101");
        addFacility("Meeting Room 102");
        addFacility("Seminar Room");
        addFacility("Training Room");
    }
    
    /**
     * 添加新设施
     */
    public boolean addFacility(String name) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        
        String trimmedName = name.trim();
        if (facilities.containsKey(trimmedName)) {
            return false; // 设施已存在
        }
        
        facilities.put(trimmedName, new Facility(trimmedName));
        return true;
    }
    
    /**
     * 获取设施
     */
    public Facility getFacility(String name) {
        if (name == null) return null;
        Facility f = facilities.get(name);
        if (f != null) return f;
        // 兼容客户端输入的单词连接形式，如 Conference_Room_A / Conference-Room-A
        String alt = name.replace('_', ' ').replace('-', ' ').trim();
        if (!alt.equals(name)) {
            f = facilities.get(alt);
            if (f != null) return f;
        }
        // 同时支持反向映射（如果服务端名称含空格，尝试去空格/下划线匹配）
        String alt2 = name.replace(" ", "_");
        f = facilities.get(alt2);
        if (f != null) return f;
        alt2 = name.replace(" ", "-");
        return facilities.get(alt2);
    }
    
    /**
     * 检查设施是否存在
     */
    public boolean facilityExists(String name) {
        return getFacility(name) != null;
    }
    
    /**
     * 获取所有设施名称
     */
    public Set<String> getAllFacilityNames() {
        return new HashSet<>(facilities.keySet());
    }
    
    /**
     * 查询设施可用性
     */
    public Map<String, List<Facility.TimeSlot>> queryAvailability(String facilityName, List<Integer> days) {
        Facility facility = getFacility(facilityName);
        if (facility == null) {
            return null; // 设施不存在
        }
        
        Map<String, List<Facility.TimeSlot>> result = new HashMap<>();
        String[] dayNames = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        
        for (Integer day : days) {
            if (day >= 0 && day < 7) {
                String dayName = dayNames[day];
                result.put(dayName, facility.getAvailableSlots(day));
            }
        }
        
        return result;
    }
    
    /**
     * 查询设施一周的可用性
     */
    public Map<String, List<Facility.TimeSlot>> queryWeeklyAvailability(String facilityName) {
        Facility facility = getFacility(facilityName);
        if (facility == null) {
            return null; // 设施不存在
        }
        
        return facility.getWeeklyAvailability();
    }
    
    /**
     * 预订设施
     */
    public Booking bookFacility(int clientId, String facilityName, int day, 
                               int startHour, int startMinute, int endHour, int endMinute) {
        Facility facility = getFacility(facilityName);
        if (facility == null) {
            return null; // 设施不存在
        }
        
        // 验证时间参数
        if (!isValidTime(startHour, startMinute) || !isValidTime(endHour, endMinute)) {
            return null; // 时间无效
        }
        
        if (startHour * 60 + startMinute >= endHour * 60 + endMinute) {
            return null; // 开始时间不能晚于或等于结束时间
        }
        
        Booking booking = new Booking(clientId, facilityName, day, startHour, startMinute, endHour, endMinute);
        
        if (facility.addBooking(booking)) {
            return booking;
        } else {
            return null; // 预订失败，时间冲突
        }
    }
    
    /**
     * 取消预订
     */
    public boolean cancelBooking(int bookingId) {
        for (Facility facility : facilities.values()) {
            if (facility.removeBooking(bookingId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 根据预订ID找到所属设施名称
     */
    public String getFacilityNameForBooking(int bookingId) {
        for (Map.Entry<String, Facility> e : facilities.entrySet()) {
            Facility f = e.getValue();
            Booking b = f.getBookingById(bookingId);
            if (b != null) {
                return f.getName();
            }
        }
        return null;
    }
    
    /**
     * 获取预订信息
     */
    public Booking getBooking(int bookingId) {
        for (Facility facility : facilities.values()) {
            Booking booking = facility.getBookingById(bookingId);
            if (booking != null) {
                return booking;
            }
        }
        return null;
    }
    
    /**
     * 修改预订时间
     */
    public boolean modifyBooking(int bookingId, int offsetMinutes) {
        Booking booking = getBooking(bookingId);
        if (booking == null) {
            return false; // 预订不存在
        }
        
        Facility facility = getFacility(booking.getFacilityName());
        if (facility == null) {
            return false; // 设施不存在
        }
        
        // 计算新的时间
        int newStartTime = booking.getStartHour() * 60 + booking.getStartMinute() + offsetMinutes;
        int newEndTime = booking.getEndHour() * 60 + booking.getEndMinute() + offsetMinutes;
        
        // 处理跨天情况
        int newDay = booking.getDay();
        if (newStartTime < 0) {
            newStartTime += 24 * 60;
            newDay = (newDay - 1 + 7) % 7;
        } else if (newStartTime >= 24 * 60) {
            newStartTime -= 24 * 60;
            newDay = (newDay + 1) % 7;
        }
        
        if (newEndTime < 0) {
            newEndTime += 24 * 60;
        } else if (newEndTime >= 24 * 60) {
            newEndTime -= 24 * 60;
        }
        
        int newStartHour = newStartTime / 60;
        int newStartMinute = newStartTime % 60;
        int newEndHour = newEndTime / 60;
        int newEndMinute = newEndTime % 60;
        
        // 验证新时间
        if (!isValidTime(newStartHour, newStartMinute) || !isValidTime(newEndHour, newEndMinute)) {
            return false; // 新时间无效
        }
        
        return facility.updateBooking(bookingId, newStartHour, newStartMinute, newEndHour, newEndMinute);
    }
    
    /**
     * 延长预订时间（非幂等操作）
     */
    public boolean extendBooking(int bookingId, int extendMinutes) {
        Booking booking = getBooking(bookingId);
        if (booking == null) {
            return false; // 预订不存在
        }
        
        Facility facility = getFacility(booking.getFacilityName());
        if (facility == null) {
            return false; // 设施不存在
        }
        
        // 计算新的结束时间
        int newEndTime = booking.getEndHour() * 60 + booking.getEndMinute() + extendMinutes;
        
        if (newEndTime < 0) {
            newEndTime += 24 * 60;
        } else if (newEndTime >= 24 * 60) {
            newEndTime -= 24 * 60;
        }
        
        int newEndHour = newEndTime / 60;
        int newEndMinute = newEndTime % 60;
        
        // 验证新时间
        if (!isValidTime(newEndHour, newEndMinute)) {
            return false; // 新时间无效
        }
        
        return facility.updateBooking(bookingId, booking.getStartHour(), booking.getStartMinute(), 
                                    newEndHour, newEndMinute);
    }
    
    /**
     * 获取所有预订
     */
    public List<Booking> getAllBookings() {
        List<Booking> allBookings = new ArrayList<>();
        for (Facility facility : facilities.values()) {
            allBookings.addAll(facility.getBookings());
        }
        return allBookings;
    }
    
    /**
     * 获取指定客户的所有预订
     */
    public List<Booking> getClientBookings(int clientId) {
        List<Booking> clientBookings = new ArrayList<>();
        for (Facility facility : facilities.values()) {
            for (Booking booking : facility.getBookings()) {
                if (booking.getClientId() == clientId) {
                    clientBookings.add(booking);
                }
            }
        }
        return clientBookings;
    }
    
    /**
     * 验证时间是否有效
     */
    private boolean isValidTime(int hour, int minute) {
        return hour >= 0 && hour < 24 && minute >= 0 && minute < 60;
    }
    
    /**
     * 获取设施统计信息
     */
    public Map<String, Object> getFacilityStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalFacilities", facilities.size());
        stats.put("totalBookings", getAllBookings().size());
        
        Map<String, Integer> bookingsPerFacility = new HashMap<>();
        for (Facility facility : facilities.values()) {
            bookingsPerFacility.put(facility.getName(), facility.getBookings().size());
        }
        stats.put("bookingsPerFacility", bookingsPerFacility);
        
        return stats;
    }
}



