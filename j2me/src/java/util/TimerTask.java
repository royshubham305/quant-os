package java.util;

public abstract class TimerTask implements Runnable {
    long next;
    long period;
    boolean fixed;
    boolean used;
    boolean cancelled;

    protected TimerTask() {
    }

    public abstract void run();

    public boolean cancel() {
        boolean was = used && !cancelled;
        cancelled = true;
        return was;
    }

    public long scheduledExecutionTime() {
        return next;
    }
}
