package javax.microedition.rms;

import java.util.Hashtable;
import java.util.Vector;

/** Saved games and scores. The page keeps the bytes, separately for each app. */
public class RecordStore {
    public static final int AUTHMODE_PRIVATE = 0;
    public static final int AUTHMODE_ANY = 1;
    private static final Hashtable OPEN = new Hashtable();
    private final String name;
    private final Vector listeners = new Vector();
    private int opened;

    private RecordStore(String name) {
        this.name = name;
    }

    private static native boolean exists(String name);

    private static native void create(String name);

    private static native void drop(String name);

    private static native String[] names();

    private static native int[] ids(String name);

    private static native int nextId(String name);

    private static native int version(String name);

    private static native long modified(String name);

    private static native byte[] read(String name, int id);

    /** False when the phone's storage is full. A null record is a deletion. */
    private static native boolean write(String name, int id, byte[] data, int off, int n);

    public static synchronized RecordStore openRecordStore(String name, boolean create) throws RecordStoreException {
        if (name.length() == 0 || name.length() > 32) throw new IllegalArgumentException();
        RecordStore s = (RecordStore) OPEN.get(name);
        if (s == null) {
            if (!exists(name)) {
                if (!create) throw new RecordStoreNotFoundException(name);
                create(name);
            }
            s = new RecordStore(name);
            OPEN.put(name, s);
        }
        s.opened++;
        return s;
    }

    public static RecordStore openRecordStore(String name, boolean create, int auth, boolean writable) throws RecordStoreException {
        return openRecordStore(name, create);
    }

    /* Another app's store: apps cannot see each other here. */
    public static RecordStore openRecordStore(String name, String vendor, String suite) throws RecordStoreException {
        throw new RecordStoreNotFoundException(name);
    }

    public static synchronized void deleteRecordStore(String name) throws RecordStoreException {
        if (OPEN.containsKey(name)) throw new RecordStoreException("still open: " + name);
        if (!exists(name)) throw new RecordStoreNotFoundException(name);
        drop(name);
    }

    public static String[] listRecordStores() {
        String[] n = names();
        return n.length == 0 ? null : n;
    }

    private void check() throws RecordStoreNotOpenException {
        if (opened <= 0) throw new RecordStoreNotOpenException(name);
    }

    private byte[] find(int id) throws RecordStoreException {
        check();
        byte[] b = read(name, id);
        if (b == null) throw new InvalidRecordIDException("record " + id);
        return b;
    }

    int[] ids() throws RecordStoreNotOpenException {
        check();
        return ids(name);
    }

    public void closeRecordStore() throws RecordStoreException {
        synchronized (RecordStore.class) {
            check();
            if (--opened == 0) {
                OPEN.remove(name);
                listeners.removeAllElements();
            }
        }
    }

    public String getName() throws RecordStoreNotOpenException {
        check();
        return name;
    }

    public int getVersion() throws RecordStoreNotOpenException {
        check();
        return version(name);
    }

    public long getLastModified() throws RecordStoreNotOpenException {
        check();
        return modified(name);
    }

    public int getNumRecords() throws RecordStoreNotOpenException {
        return ids().length;
    }

    public int getNextRecordID() throws RecordStoreException {
        check();
        return nextId(name);
    }

    public int getSize() throws RecordStoreNotOpenException {
        int[] all = ids();
        int n = 0;
        for (int i = 0; i < all.length; i++) n += read(name, all[i]).length;
        return n;
    }

    public int getSizeAvailable() throws RecordStoreNotOpenException {
        check();
        return 512 << 10;
    }

    public synchronized int addRecord(byte[] data, int off, int n) throws RecordStoreException {
        check();
        int id = nextId(name);
        if (data == null) data = new byte[0];
        if (!write(name, id, data, off, n)) throw new RecordStoreFullException();
        for (int i = 0; i < listeners.size(); i++) ((RecordListener) listeners.elementAt(i)).recordAdded(this, id);
        return id;
    }

    public synchronized void setRecord(int id, byte[] data, int off, int n) throws RecordStoreException {
        find(id);
        if (data == null) data = new byte[0];
        if (!write(name, id, data, off, n)) throw new RecordStoreFullException();
        for (int i = 0; i < listeners.size(); i++) ((RecordListener) listeners.elementAt(i)).recordChanged(this, id);
    }

    public synchronized void deleteRecord(int id) throws RecordStoreException {
        find(id);
        write(name, id, null, 0, 0);
        for (int i = 0; i < listeners.size(); i++) ((RecordListener) listeners.elementAt(i)).recordDeleted(this, id);
    }

    /* The specification returns null for an empty record. */
    public byte[] getRecord(int id) throws RecordStoreException {
        byte[] b = find(id);
        return b.length == 0 ? null : b;
    }

    public int getRecord(int id, byte[] to, int off) throws RecordStoreException {
        byte[] b = find(id);
        System.arraycopy(b, 0, to, off, b.length);
        return b.length;
    }

    public int getRecordSize(int id) throws RecordStoreException {
        return find(id).length;
    }

    public RecordEnumeration enumerateRecords(RecordFilter f, RecordComparator c, boolean keepUpdated) throws RecordStoreNotOpenException {
        check();
        return new Records(this, f, c, keepUpdated);
    }

    public void addRecordListener(RecordListener l) {
        if (!listeners.contains(l)) listeners.addElement(l);
    }

    public void removeRecordListener(RecordListener l) {
        listeners.removeElement(l);
    }

    public void setMode(int auth, boolean writable) {
    }
}
