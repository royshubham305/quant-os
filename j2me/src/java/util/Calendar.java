package java.util;

public class Calendar {
    public static final int YEAR = 1;
    public static final int MONTH = 2;
    public static final int DATE = 5;
    public static final int DAY_OF_MONTH = 5;
    public static final int DAY_OF_WEEK = 7;
    public static final int AM_PM = 9;
    public static final int HOUR = 10;
    public static final int HOUR_OF_DAY = 11;
    public static final int MINUTE = 12;
    public static final int SECOND = 13;
    public static final int MILLISECOND = 14;
    public static final int SUNDAY = 1;
    public static final int MONDAY = 2;
    public static final int TUESDAY = 3;
    public static final int WEDNESDAY = 4;
    public static final int THURSDAY = 5;
    public static final int FRIDAY = 6;
    public static final int SATURDAY = 7;
    public static final int JANUARY = 0;
    public static final int FEBRUARY = 1;
    public static final int MARCH = 2;
    public static final int APRIL = 3;
    public static final int MAY = 4;
    public static final int JUNE = 5;
    public static final int JULY = 6;
    public static final int AUGUST = 7;
    public static final int SEPTEMBER = 8;
    public static final int OCTOBER = 9;
    public static final int NOVEMBER = 10;
    public static final int DECEMBER = 11;
    public static final int AM = 0;
    public static final int PM = 1;
    private static final long DAY = 86400000L;

    private final int[] f = new int[15];
    private TimeZone zone;
    private long time;
    private boolean dirty;

    protected Calendar() {
        zone = TimeZone.getDefault();
        setTimeInMillis(System.currentTimeMillis());
    }

    public static Calendar getInstance() {
        return new Calendar();
    }

    public static Calendar getInstance(TimeZone zone) {
        Calendar c = new Calendar();
        c.setTimeZone(zone);
        return c;
    }

    /* Days since 1970 for a date, and back (Howard Hinnant's algorithms). */
    private static long days(int y, int m, int d) {
        y += m / 12;
        m %= 12;
        if (m < 0) {
            m += 12;
            y--;
        }
        m++;
        if (m <= 2) y--;
        long era = (y >= 0 ? y : y - 399) / 400;
        long yoe = y - era * 400;
        long doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468;
    }

    private void fields() {
        long t = time + zone.offsetAt(time);
        long day = t / DAY;
        int ms = (int) (t % DAY);
        if (ms < 0) {
            ms += DAY;
            day--;
        }
        long z = day + 719468;
        long era = (z >= 0 ? z : z - 146096) / 146097;
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        int m = (int) (mp < 10 ? mp + 3 : mp - 9);
        f[YEAR] = (int) (yoe + era * 400) + (m <= 2 ? 1 : 0);
        f[MONTH] = m - 1;
        f[DATE] = (int) (doy - (153 * mp + 2) / 5 + 1);
        f[DAY_OF_WEEK] = (int) (((day + 4) % 7 + 7) % 7) + 1;
        f[HOUR_OF_DAY] = ms / 3600000;
        f[HOUR] = f[HOUR_OF_DAY] % 12;
        f[AM_PM] = f[HOUR_OF_DAY] / 12;
        f[MINUTE] = ms / 60000 % 60;
        f[SECOND] = ms / 1000 % 60;
        f[MILLISECOND] = ms % 1000;
        dirty = false;
    }

    private void settle() {
        if (!dirty) return;
        long t = days(f[YEAR], f[MONTH], f[DATE]) * DAY + f[HOUR_OF_DAY] * 3600000L
                + f[MINUTE] * 60000L + f[SECOND] * 1000L + f[MILLISECOND];
        time = t - zone.offsetAt(t);
        fields();
    }

    public final int get(int field) {
        settle();
        return f[field];
    }

    public final void set(int field, int value) {
        /* Several set() calls describe one date, so plain fields wait. */
        boolean first = !dirty;
        if (field == HOUR || field == AM_PM || field == DAY_OF_WEEK) settle();
        if (field == DAY_OF_WEEK) {
            f[DATE] += value - f[DAY_OF_WEEK];
        } else if (field == HOUR) {
            f[HOUR_OF_DAY] = value + 12 * f[AM_PM];
        } else if (field == AM_PM) {
            f[HOUR_OF_DAY] = f[HOUR] + 12 * value;
        } else {
            f[field] = value;
        }
        /* Year or month alone must not roll the 31st into the next month. */
        if (first && (field == YEAR || field == MONTH)) {
            int last = (int) (days(f[YEAR], f[MONTH] + 1, 1) - days(f[YEAR], f[MONTH], 1));
            if (f[DATE] > last) f[DATE] = last;
        }
        dirty = true;
    }

    public final Date getTime() {
        return new Date(getTimeInMillis());
    }

    public final void setTime(Date d) {
        setTimeInMillis(d.getTime());
    }

    protected long getTimeInMillis() {
        settle();
        return time;
    }

    protected void setTimeInMillis(long t) {
        time = t;
        fields();
    }

    public TimeZone getTimeZone() {
        return zone;
    }

    public void setTimeZone(TimeZone z) {
        settle();
        zone = z;
        fields();
    }

    public boolean before(Object o) {
        return o instanceof Calendar && getTimeInMillis() < ((Calendar) o).getTimeInMillis();
    }

    public boolean after(Object o) {
        return o instanceof Calendar && getTimeInMillis() > ((Calendar) o).getTimeInMillis();
    }

    public boolean equals(Object o) {
        return o instanceof Calendar && getTimeInMillis() == ((Calendar) o).getTimeInMillis();
    }

    public int hashCode() {
        return (int) getTimeInMillis();
    }

    private static String two(int n) {
        return n < 10 ? "0" + n : "" + n;
    }

    public String toString() {
        settle();
        return "SunMonTueWedThuFriSat".substring(f[DAY_OF_WEEK] * 3 - 3, f[DAY_OF_WEEK] * 3) + " "
                + "JanFebMarAprMayJunJulAugSepOctNovDec".substring(f[MONTH] * 3, f[MONTH] * 3 + 3) + " "
                + two(f[DATE]) + " " + two(f[HOUR_OF_DAY]) + ":" + two(f[MINUTE]) + ":" + two(f[SECOND])
                + " " + zone.getID() + " " + f[YEAR];
    }
}
