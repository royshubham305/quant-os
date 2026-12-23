package javax.microedition.lcdui;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

public class DateField extends Item {
    public static final int DATE = 1;
    public static final int TIME = 2;
    public static final int DATE_TIME = 3;
    private int mode;
    private Date date;

    public DateField(String label, int mode) {
        super(label);
        setInputMode(mode);
    }

    public DateField(String label, int mode, TimeZone zone) {
        this(label, mode);
    }

    private static String two(int n) {
        return n < 10 ? "0" + n : "" + n;
    }

    void build(int id) {
        String s = "";
        if (date != null) {
            Calendar c = Calendar.getInstance();
            c.setTime(date);
            String day = c.get(Calendar.YEAR) + "-" + two(c.get(Calendar.MONTH) + 1) + "-" + two(c.get(Calendar.DATE));
            String time = two(c.get(Calendar.HOUR_OF_DAY)) + ":" + two(c.get(Calendar.MINUTE));
            s = mode == DATE ? day : mode == TIME ? time : day + "T" + time;
        }
        quant.Ui.date(id, label, mode, s);
    }

    boolean event(int value, String s) {
        if (s.length() == 0) {
            date = null;
            return true;
        }
        Calendar c = Calendar.getInstance();
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        int at = 0;
        if (mode != TIME) {
            c.set(Calendar.YEAR, Integer.parseInt(s.substring(0, 4)));
            c.set(Calendar.MONTH, Integer.parseInt(s.substring(5, 7)) - 1);
            c.set(Calendar.DATE, Integer.parseInt(s.substring(8, 10)));
            at = 11;
        }
        c.set(Calendar.HOUR_OF_DAY, mode == DATE ? 0 : Integer.parseInt(s.substring(at, at + 2)));
        c.set(Calendar.MINUTE, mode == DATE ? 0 : Integer.parseInt(s.substring(at + 3, at + 5)));
        date = c.getTime();
        return true;
    }

    public Date getDate() {
        return date;
    }

    public void setDate(Date d) {
        date = d;
        changed();
    }

    public int getInputMode() {
        return mode;
    }

    public void setInputMode(int m) {
        if (m < DATE || m > DATE_TIME) throw new IllegalArgumentException();
        mode = m;
        changed();
    }
}
