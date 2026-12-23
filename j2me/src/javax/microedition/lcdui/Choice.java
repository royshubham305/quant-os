package javax.microedition.lcdui;

public interface Choice {
    int EXCLUSIVE = 1;
    int MULTIPLE = 2;
    int IMPLICIT = 3;
    int POPUP = 4;
    int TEXT_WRAP_DEFAULT = 0;
    int TEXT_WRAP_ON = 1;
    int TEXT_WRAP_OFF = 2;

    int size();

    String getString(int i);

    Image getImage(int i);

    int append(String s, Image i);

    void insert(int at, String s, Image i);

    void delete(int at);

    void deleteAll();

    void set(int at, String s, Image i);

    boolean isSelected(int i);

    int getSelectedIndex();

    int getSelectedFlags(boolean[] on);

    void setSelectedIndex(int i, boolean on);

    void setSelectedFlags(boolean[] on);

    void setFitPolicy(int p);

    int getFitPolicy();

    void setFont(int i, Font f);

    Font getFont(int i);
}
