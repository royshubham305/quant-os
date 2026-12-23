package javax.microedition.lcdui;

import quant.Main;
import quant.Ui;

public abstract class Screen extends Displayable {
    Screen() {
    }

    abstract int kind();

    abstract void build();

    void changed() {
        if (isShown()) Main.post(Display.REBUILD);
    }

    private void rebuild() {
        Ui.begin(kind(), title, ticker == null ? null : ticker.getString());
        build();
        Ui.end();
    }

    void show(boolean fresh) {
        rebuild();
        super.show(fresh);
    }

    void event(int type, int a, int b) {
        if (type == Display.REBUILD) rebuild();
        else super.event(type, a, b);
    }
}
