package java.util;

public class TimeZone {
    private final String id;
    private final boolean local;

    TimeZone(String id, boolean local) {
        this.id = id;
        this.local = local;
    }

    static native int localOffset(long time);

    int offsetAt(long time) {
        return local ? localOffset(time) : 0;
    }

    public static TimeZone getDefault() {
        return new TimeZone("Local", true);
    }

    public static TimeZone getTimeZone(String id) {
        return "GMT".equals(id) || "UTC".equals(id) ? new TimeZone(id, false) : getDefault();
    }

    public static String[] getAvailableIDs() {
        return new String[] {"GMT", "UTC", "Local"};
    }

    public String getID() {
        return id;
    }

    public int getRawOffset() {
        return offsetAt(System.currentTimeMillis());
    }

    public int getOffset(int era, int year, int month, int day, int weekday, int ms) {
        return getRawOffset();
    }

    public boolean useDaylightTime() {
        return false;
    }
}
