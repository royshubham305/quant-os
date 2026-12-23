package java.util;

public class Hashtable<K, V> {
    private static final class Entry {
        int hash;
        Object key;
        Object value;
        Entry next;
    }

    private Entry[] table;
    private int count;

    public Hashtable() {
        this(11);
    }

    public Hashtable(int capacity) {
        if (capacity < 0) throw new IllegalArgumentException();
        table = new Entry[Math.max(capacity, 1)];
    }

    public int size() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0;
    }

    private Entry find(Object key) {
        int h = key.hashCode();
        for (Entry e = table[(h & 0x7fffffff) % table.length]; e != null; e = e.next) {
            if (e.hash == h && e.key.equals(key)) return e;
        }
        return null;
    }

    public synchronized V get(Object key) {
        Entry e = find(key);
        return e == null ? null : (V) e.value;
    }

    public synchronized boolean containsKey(Object key) {
        return find(key) != null;
    }

    public synchronized boolean contains(Object value) {
        if (value == null) throw new NullPointerException();
        for (int i = 0; i < table.length; i++) {
            for (Entry e = table[i]; e != null; e = e.next) if (e.value.equals(value)) return true;
        }
        return false;
    }

    public synchronized V put(K key, V value) {
        if (value == null) throw new NullPointerException();
        Entry e = find(key);
        if (e != null) {
            Object old = e.value;
            e.value = value;
            return (V) old;
        }
        if (count >= table.length * 3 / 4) rehash();
        e = new Entry();
        e.hash = key.hashCode();
        e.key = key;
        e.value = value;
        int i = (e.hash & 0x7fffffff) % table.length;
        e.next = table[i];
        table[i] = e;
        count++;
        return null;
    }

    protected void rehash() {
        Entry[] old = table;
        table = new Entry[old.length * 2 + 1];
        for (int i = 0; i < old.length; i++) {
            for (Entry e = old[i]; e != null; ) {
                Entry next = e.next;
                int at = (e.hash & 0x7fffffff) % table.length;
                e.next = table[at];
                table[at] = e;
                e = next;
            }
        }
    }

    public synchronized V remove(Object key) {
        int h = key.hashCode();
        int i = (h & 0x7fffffff) % table.length;
        Entry before = null;
        for (Entry e = table[i]; e != null; before = e, e = e.next) {
            if (e.hash == h && e.key.equals(key)) {
                if (before == null) table[i] = e.next;
                else before.next = e.next;
                count--;
                return (V) e.value;
            }
        }
        return null;
    }

    public synchronized void clear() {
        for (int i = 0; i < table.length; i++) table[i] = null;
        count = 0;
    }

    /* A snapshot, so changing the table while walking it is safe. */
    private synchronized Enumeration list(boolean keys) {
        Vector v = new Vector(Math.max(count, 1));
        for (int i = table.length - 1; i >= 0; i--) {
            for (Entry e = table[i]; e != null; e = e.next) v.addElement(keys ? e.key : e.value);
        }
        return v.elements();
    }

    public Enumeration<K> keys() {
        return list(true);
    }

    public Enumeration<V> elements() {
        return list(false);
    }

    public synchronized String toString() {
        StringBuffer b = new StringBuffer("{");
        Enumeration k = keys();
        while (k.hasMoreElements()) {
            Object key = k.nextElement();
            b.append(key).append("=").append(get(key));
            if (k.hasMoreElements()) b.append(", ");
        }
        return b.append("}").toString();
    }
}
