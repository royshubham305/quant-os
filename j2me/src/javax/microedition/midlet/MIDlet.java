package javax.microedition.midlet;

import javax.microedition.io.ConnectionNotFoundException;

public abstract class MIDlet {
    protected MIDlet() {
    }

    protected abstract void startApp() throws MIDletStateChangeException;

    protected abstract void pauseApp();

    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;

    public final void $start() throws MIDletStateChangeException {
        startApp();
    }

    public final void $destroy() throws MIDletStateChangeException {
        destroyApp(true);
    }

    public final void notifyDestroyed() {
        quant.Main.exit();
    }

    public final void notifyPaused() {
    }

    public final void resumeRequest() {
    }

    public final String getAppProperty(String name) {
        return quant.Ui.property(name);
    }

    /** Games never open links by themselves in Quant OS. */
    public final boolean platformRequest(String url) throws ConnectionNotFoundException {
        throw new ConnectionNotFoundException("links are switched off for J2ME apps");
    }

    public final int checkPermission(String permission) {
        return 0;
    }
}
