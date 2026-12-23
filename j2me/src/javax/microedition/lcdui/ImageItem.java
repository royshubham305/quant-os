package javax.microedition.lcdui;

public class ImageItem extends Item {
    private Image image;
    private String alt;
    private final int look;

    public ImageItem(String label, Image image, int layout, String alt) {
        this(label, image, layout, alt, PLAIN);
    }

    public ImageItem(String label, Image image, int layout, String alt, int look) {
        super(label);
        this.image = image;
        this.alt = alt;
        this.look = look;
        setLayout(layout);
    }

    void build(int id) {
        quant.Ui.image(id, label, image, alt, hasAction());
    }

    public Image getImage() {
        return image;
    }

    public void setImage(Image i) {
        image = i;
        changed();
    }

    public String getAltText() {
        return alt;
    }

    public void setAltText(String s) {
        alt = s;
        changed();
    }

    public int getAppearanceMode() {
        return look;
    }
}
