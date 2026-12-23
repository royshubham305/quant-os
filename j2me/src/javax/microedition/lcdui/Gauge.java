package javax.microedition.lcdui;

public class Gauge extends Item {
    public static final int INDEFINITE = -1;
    public static final int CONTINUOUS_IDLE = 0;
    public static final int INCREMENTAL_IDLE = 1;
    public static final int CONTINUOUS_RUNNING = 2;
    public static final int INCREMENTAL_UPDATING = 3;
    private final boolean interactive;
    private int max;
    private int value;

    public Gauge(String label, boolean interactive, int max, int value) {
        super(label);
        this.interactive = interactive;
        this.max = max;
        this.value = value;
    }

    void build(int id) {
        quant.Ui.gauge(id, label, interactive, max, value);
    }

    boolean event(int v, String text) {
        value = Math.max(0, Math.min(v, max));
        return true;
    }

    public int getValue() {
        return value;
    }

    public void setValue(int v) {
        value = max == INDEFINITE ? v : Math.max(0, Math.min(v, max));
        changed();
    }

    public int getMaxValue() {
        return max;
    }

    public void setMaxValue(int m) {
        max = m;
        setValue(value);
    }

    public boolean isInteractive() {
        return interactive;
    }
}
