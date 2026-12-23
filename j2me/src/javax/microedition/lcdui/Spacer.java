package javax.microedition.lcdui;

public class Spacer extends Item {
    public Spacer(int w, int h) {
        super(null);
        if (w < 0 || h < 0) throw new IllegalArgumentException();
    }

    void build(int id) {
        quant.Ui.text(id, null, "", 0, false);
    }

    public void setMinimumSize(int w, int h) {
    }
}
