package java.lang;

public class Thread implements Runnable {
    public static final int MIN_PRIORITY = 1;
    public static final int NORM_PRIORITY = 5;
    public static final int MAX_PRIORITY = 10;
    private static int count;
    private Runnable target;
    private String name;
    private int priority = NORM_PRIORITY;
    private boolean started;
    private boolean alive;

    public Thread() {
        this(null, null);
    }

    public Thread(String name) {
        this(null, name);
    }

    public Thread(Runnable target) {
        this(target, null);
    }

    public Thread(Runnable target, String name) {
        this.target = target;
        this.name = name == null ? "Thread-" + count++ : name;
    }

    private native void start0();

    public static native Thread currentThread();

    public static native void yield();

    public static native void sleep(long ms) throws InterruptedException;

    public static native int activeCount();

    public native void interrupt();

    public synchronized void start() {
        if (started) throw new IllegalThreadStateException();
        started = true;
        alive = true;
        start0();
    }

    public void run() {
        if (target != null) target.run();
    }

    /* The interpreter starts every new thread here. */
    private void entry() {
        try {
            run();
        } catch (Throwable t) {
            t.printStackTrace();
        } finally {
            synchronized (this) {
                alive = false;
                notifyAll();
            }
        }
    }

    public final synchronized void join() throws InterruptedException {
        while (alive) wait();
    }

    public final boolean isAlive() {
        return alive;
    }

    public final void setPriority(int p) {
        if (p < MIN_PRIORITY || p > MAX_PRIORITY) throw new IllegalArgumentException();
        priority = p;
    }

    public final int getPriority() {
        return priority;
    }

    public final String getName() {
        return name;
    }

    public String toString() {
        return "Thread[" + name + "," + priority + "]";
    }
}
