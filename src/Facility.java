import java.util.*;

/**
 * 设施类，表示一个可预订的设施（如会议室、演讲厅等）
 */
public class Facility {
    private String name;
    private Map<String, List<TimeSlot>> weeklyAvailability; // 一周的可用时间段
    private List<Booking> bookings; // 当前预订列表
    
    public Facility(String name) {
        this.name = name;
        this.weeklyAvailability = new HashMap<>();
        this.bookings = new ArrayList<>();
        initializeWeeklyAvailability();
    }
    
    /**
     * 初始化一周的可用时间段
     * 默认每天24小时可用
     */
    private void initializeWeeklyAvailability() {
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        for (String day : days) {
            List<TimeSlot> slots = new ArrayList<>();
            // 默认每天0:00-23:59可用
            slots.add(new TimeSlot(0, 0, 23, 59));
            weeklyAvailability.put(day, slots);
        }
    }
    
    public String getName() {
        return name;
    }
    
    public List<Booking> getBookings() {
        return new ArrayList<>(bookings);
    }
    
    /**
     * 检查指定时间段是否可用
     */
    public boolean isAvailable(int day, int startHour, int startMinute, int endHour, int endMinute) {
        String dayName = getDayName(day);
        List<TimeSlot> daySlots = weeklyAvailability.get(dayName);
        
        // 检查是否在基本可用时间内
        boolean inBasicAvailability = false;
        for (TimeSlot slot : daySlots) {
            if (slot.contains(startHour, startMinute, endHour, endMinute)) {
                inBasicAvailability = true;
                break;
            }
        }
        
        if (!inBasicAvailability) {
            return false;
        }
        
        // 检查是否有冲突的预订
        for (Booking booking : bookings) {
            if (booking.getDay() == day && booking.overlaps(startHour, startMinute, endHour, endMinute)) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 添加预订
     */
    public boolean addBooking(Booking booking) {
        if (isAvailable(booking.getDay(), booking.getStartHour(), booking.getStartMinute(),
                       booking.getEndHour(), booking.getEndMinute())) {
            bookings.add(booking);
            return true;
        }
        return false;
    }
    
    /**
     * 移除预订
     */
    public boolean removeBooking(int bookingId) {
        return bookings.removeIf(booking -> booking.getId() == bookingId);
    }
    
    /**
     * 更新预订时间
     */
    public boolean updateBooking(int bookingId, int newStartHour, int newStartMinute, 
                                int newEndHour, int newEndMinute) {
        Booking booking = getBookingById(bookingId);
        if (booking == null) {
            return false;
        }
        
        // 临时移除预订
        bookings.remove(booking);
        
        // 检查新时间是否可用
        if (isAvailable(booking.getDay(), newStartHour, newStartMinute, newEndHour, newEndMinute)) {
            booking.updateTime(newStartHour, newStartMinute, newEndHour, newEndMinute);
            bookings.add(booking);
            return true;
        } else {
            // 恢复原预订
            bookings.add(booking);
            return false;
        }
    }
    
    /**
     * 根据ID获取预订
     */
    public Booking getBookingById(int bookingId) {
        for (Booking booking : bookings) {
            if (booking.getId() == bookingId) {
                return booking;
            }
        }
        return null;
    }
    
    /**
     * 获取指定日期的可用时间段
     */
    public List<TimeSlot> getAvailableSlots(int day) {
        String dayName = getDayName(day);
        List<TimeSlot> daySlots = weeklyAvailability.get(dayName);
        List<TimeSlot> availableSlots = new ArrayList<>();
        
        for (TimeSlot slot : daySlots) {
            List<TimeSlot> freeSlots = slot.getFreeSlots(bookings, day);
            availableSlots.addAll(freeSlots);
        }
        
        return availableSlots;
    }
    
    /**
     * 获取一周的可用性信息
     */
    public Map<String, List<TimeSlot>> getWeeklyAvailability() {
        Map<String, List<TimeSlot>> result = new HashMap<>();
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        
        for (int i = 0; i < days.length; i++) {
            result.put(days[i], getAvailableSlots(i));
        }
        
        return result;
    }
    
    private String getDayName(int day) {
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        if (day >= 0 && day < days.length) {
            return days[day];
        }
        return "Monday";
    }
    
    /**
     * 时间段类
     */
    public static class TimeSlot {
        private int startHour;
        private int startMinute;
        private int endHour;
        private int endMinute;
        
        public TimeSlot(int startHour, int startMinute, int endHour, int endMinute) {
            this.startHour = startHour;
            this.startMinute = startMinute;
            this.endHour = endHour;
            this.endMinute = endMinute;
        }
        
        public boolean contains(int startH, int startM, int endH, int endM) {
            int startTime = startH * 60 + startM;
            int endTime = endH * 60 + endM;
            int slotStart = startHour * 60 + startMinute;
            int slotEnd = endHour * 60 + endMinute;
            
            return startTime >= slotStart && endTime <= slotEnd;
        }
        
        public List<TimeSlot> getFreeSlots(List<Booking> bookings, int day) {
            List<TimeSlot> freeSlots = new ArrayList<>();
            List<TimeSlot> bookedSlots = new ArrayList<>();
            
            // 收集该日期的所有预订时间段
            for (Booking booking : bookings) {
                if (booking.getDay() == day) {
                    bookedSlots.add(new TimeSlot(booking.getStartHour(), booking.getStartMinute(),
                                               booking.getEndHour(), booking.getEndMinute()));
                }
            }
            
            // 按开始时间排序
            bookedSlots.sort((a, b) -> {
                int timeA = a.startHour * 60 + a.startMinute;
                int timeB = b.startHour * 60 + b.startMinute;
                return Integer.compare(timeA, timeB);
            });
            
            int currentStart = startHour * 60 + startMinute;
            int slotEnd = endHour * 60 + endMinute;
            
            for (TimeSlot booked : bookedSlots) {
                int bookedStart = booked.startHour * 60 + booked.startMinute;
                int bookedEnd = booked.endHour * 60 + booked.endMinute;
                
                if (currentStart < bookedStart) {
                    // 添加空闲时间段
                    freeSlots.add(new TimeSlot(currentStart / 60, currentStart % 60,
                                             bookedStart / 60, bookedStart % 60));
                }
                currentStart = Math.max(currentStart, bookedEnd);
            }
            
            // 添加最后一段空闲时间
            if (currentStart < slotEnd) {
                freeSlots.add(new TimeSlot(currentStart / 60, currentStart % 60,
                                         slotEnd / 60, slotEnd % 60));
            }
            
            return freeSlots;
        }
        
        public int getStartHour() { return startHour; }
        public int getStartMinute() { return startMinute; }
        public int getEndHour() { return endHour; }
        public int getEndMinute() { return endMinute; }
        
        @Override
        public String toString() {
            return String.format("%02d:%02d-%02d:%02d", startHour, startMinute, endHour, endMinute);
        }
    }
}



