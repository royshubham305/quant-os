package java.lang;

public final class Character {
    public static final char MIN_VALUE = 0;
    public static final char MAX_VALUE = 0xffff;
    public static final int MIN_RADIX = 2;
    public static final int MAX_RADIX = 36;
    private final char value;

    public Character(char value) {
        this.value = value;
    }

    public static Character valueOf(char c) {
        return new Character(c);
    }

    public char charValue() {
        return value;
    }

    public int hashCode() {
        return value;
    }

    public boolean equals(Object o) {
        return o instanceof Character && ((Character) o).value == value;
    }

    public String toString() {
        return String.valueOf(value);
    }

    public static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    public static boolean isLowerCase(char c) {
        return toUpperCase(c) != c;
    }

    public static boolean isUpperCase(char c) {
        return toLowerCase(c) != c;
    }

    public static char toLowerCase(char c) {
        return String.valueOf(c).toLowerCase().charAt(0);
    }

    public static char toUpperCase(char c) {
        return String.valueOf(c).toUpperCase().charAt(0);
    }

    public static int digit(char c, int radix) {
        int d = -1;
        if (c >= '0' && c <= '9') d = c - '0';
        else if (c >= 'a' && c <= 'z') d = c - 'a' + 10;
        else if (c >= 'A' && c <= 'Z') d = c - 'A' + 10;
        return d < radix ? d : -1;
    }
}
