package javax.microedition.rms;

/** One walk over a store, filtered and sorted. */
final class Records implements RecordEnumeration, RecordListener {
    private final RecordStore store;
    private final RecordFilter filter;
    private final RecordComparator order;
    private int[] ids = new int[0];
    private int at = -1;
    private boolean kept;

    Records(RecordStore store, RecordFilter filter, RecordComparator order, boolean kept) {
        this.store = store;
        this.filter = filter;
        this.order = order;
        rebuild();
        keepUpdated(kept);
    }

    public void rebuild() {
        at = -1;
        try {
            int[] all = store.ids();
            int n = 0;
            int[] found = new int[all.length];
            for (int i = 0; i < all.length; i++) {
                byte[] r = store.getRecord(all[i]);
                if (filter != null && !filter.matches(r)) continue;
                int k = n++;
                if (order != null) {
                    while (k > 0 && order.compare(store.getRecord(found[k - 1]), r) == RecordComparator.FOLLOWS) {
                        found[k] = found[k - 1];
                        k--;
                    }
                }
                found[k] = all[i];
            }
            ids = new int[n];
            System.arraycopy(found, 0, ids, 0, n);
        } catch (RecordStoreException e) {
            ids = new int[0];
        }
    }

    public int numRecords() {
        return ids.length;
    }

    public int nextRecordId() throws InvalidRecordIDException {
        if (at + 1 >= ids.length) throw new InvalidRecordIDException();
        return ids[++at];
    }

    public byte[] nextRecord() throws RecordStoreException {
        return store.getRecord(nextRecordId());
    }

    public int previousRecordId() throws InvalidRecordIDException {
        if (at == -1) at = ids.length;
        if (at <= 0) throw new InvalidRecordIDException();
        return ids[--at];
    }

    public byte[] previousRecord() throws RecordStoreException {
        return store.getRecord(previousRecordId());
    }

    public boolean hasNextElement() {
        return at + 1 < ids.length;
    }

    public boolean hasPreviousElement() {
        return at == -1 ? ids.length > 0 : at > 0;
    }

    public void reset() {
        at = -1;
    }

    public void keepUpdated(boolean keep) {
        if (keep && !kept) store.addRecordListener(this);
        if (!keep && kept) store.removeRecordListener(this);
        kept = keep;
    }

    public boolean isKeptUpdated() {
        return kept;
    }

    public void destroy() {
        keepUpdated(false);
        ids = new int[0];
    }

    public void recordAdded(RecordStore s, int id) {
        rebuild();
    }

    public void recordChanged(RecordStore s, int id) {
        rebuild();
    }

    public void recordDeleted(RecordStore s, int id) {
        rebuild();
    }
}
