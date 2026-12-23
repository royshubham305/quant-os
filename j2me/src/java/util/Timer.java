package java.util;

public class Timer {
    private final Vector tasks = new Vector();
    private boolean cancelled;

    public Timer() {
        new Thread() {
            public void run() {
                loop();
            }
        }.start();
    }

    private void loop() {
        while (true) {
            TimerTask task = null;
            synchronized (tasks) {
                if (cancelled) return;
                long now = System.currentTimeMillis();
                for (int i = tasks.size() - 1; i >= 0; i--) {
                    TimerTask t = (TimerTask) tasks.elementAt(i);
                    if (t.cancelled) tasks.removeElementAt(i);
                    else if (task == null || t.next < task.next) task = t;
                }
                if (task == null || task.next > now) {
                    try {
                        tasks.wait(task == null ? 0 : task.next - now);
                    } catch (InterruptedException e) {
                        /* look again */
                    }
                    continue;
                }
                if (task.period <= 0) tasks.removeElement(task);
            }
            long due = task.next;
            if (task.period > 0) {
                long now = System.currentTimeMillis();
                /* After a long pause, do not fire a burst of missed runs. */
                task.next = task.fixed && now - due < 1000 ? due + task.period : now + task.period;
            }
            try {
                task.run();
            } catch (Throwable t) {
                t.printStackTrace();
                task.cancel();
            }
        }
    }

    private void add(TimerTask t, long first, long period, boolean fixed) {
        if (first < 0) throw new IllegalArgumentException();
        synchronized (tasks) {
            if (cancelled || t.used) throw new IllegalStateException();
            t.used = true;
            t.next = first;
            t.period = period;
            t.fixed = fixed;
            tasks.addElement(t);
            tasks.notify();
        }
    }

    private static long in(long delay) {
        if (delay < 0) throw new IllegalArgumentException();
        return System.currentTimeMillis() + delay;
    }

    private static long every(long period) {
        if (period <= 0) throw new IllegalArgumentException();
        return period;
    }

    public void schedule(TimerTask t, long delay) {
        add(t, in(delay), 0, false);
    }

    public void schedule(TimerTask t, Date at) {
        add(t, at.getTime(), 0, false);
    }

    public void schedule(TimerTask t, long delay, long period) {
        add(t, in(delay), every(period), false);
    }

    public void schedule(TimerTask t, Date at, long period) {
        add(t, at.getTime(), every(period), false);
    }

    public void scheduleAtFixedRate(TimerTask t, long delay, long period) {
        add(t, in(delay), every(period), true);
    }

    public void scheduleAtFixedRate(TimerTask t, Date at, long period) {
        add(t, at.getTime(), every(period), true);
    }

    public void cancel() {
        synchronized (tasks) {
            cancelled = true;
            tasks.removeAllElements();
            tasks.notify();
        }
    }
}
