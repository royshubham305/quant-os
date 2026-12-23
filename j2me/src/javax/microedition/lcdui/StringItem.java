package javax.microedition.lcdui;

public class StringItem extends Item {
    private String text;
    private final int look;
    private Font font;

    public StringItem(String label, String text) {
        this(label, text, PLAIN);
    }

    public StringItem(String label, String text, int look) {
        super(label);
        this.text = text;
        this.look = look;
    }

    void build(int id) {
        quant.Ui.text(id, label, text, look, hasAction());
    }

    public String getText() {
        return text;
    }

    public void setText(String s) {
        text = s;
        changed();
    }

    public int getAppearanceMode() {
        return look;
    }

    public Font getFont() {
        return font == null ? Font.getDefaultFont() : font;
    }

    public void setFont(Font f) {
        font = f;
    }
}
