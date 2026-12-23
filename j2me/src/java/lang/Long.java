package java.lang;

public final class Long {
    public static final long MIN_VALUE = 0x8000000000000000L;
    public static final long MAX_VALUE = 0x7fffffffffffffffL;
    private final long value;

    public Long(long value) {
        this.value = value;
    }

    public static Long valueOf(long l) {
        return new Long(l);
    }

    public static long parseLong(String s) {
        return parseLong(s, 10);
    }

    public static long parseLong(String s, int radix) {
        if (s == null) throw new NumberFormatException("null");
        int n = s.length(), i = 0;
        boolean minus = n > 0 && s.charAt(0) == '-';
        if (minus) i++;
        if (i >= n) throw new NumberFormatException(s);
        long r = 0;
        for (; i < n; i++) {
            int d = Character.digit(s.charAt(i), radix);
            if (d < 0 || r < (MIN_VALUE + d) / radix) throw new NumberFormatException(s);
            r = r * radix - d;
        }
        if (!minus && r == MIN_VALUE) throw new NumberFormatException(s);
        return minus ? r : -r;
    }

    public static String toString(long l) {
        return String.valueOf(l);
    }

    public static native String toString(long l, int radix);

    public int intValue() {
        return (int) value;
    }

    public long longValue() {
        return value;
    }

    public float floatValue() {
        return value;
    }

    public double doubleValue() {
        return value;
    }

    public int hashCode() {
        return (int) (value ^ (value >>> 32));
    }

    public boolean equals(Object o) {
        return o instanceof Long && ((Long) o).value == value;
    }

    public String toString() {
        return String.valueOf(value);
    }
}
