package javax.microedition.lcdui;

public class AlertType {
    public static final AlertType INFO = new AlertType(1);
    public static final AlertType WARNING = new AlertType(2);
    public static final AlertType ERROR = new AlertType(3);
    public static final AlertType ALARM = new AlertType(4);
    public static final AlertType CONFIRMATION = new AlertType(5);
    private final int type;

    AlertType(int type) {
        this.type = type;
    }

    public boolean playSound(Display d) {
        if (d == null) throw new NullPointerException();
        quant.Ui.beep(type);
        return true;
    }
}
