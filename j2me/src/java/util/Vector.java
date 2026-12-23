package java.util;

public class Vector<E> {
    protected Object[] elementData;
    protected int elementCount;
    protected int capacityIncrement;

    public Vector() {
        this(10, 0);
    }

    public Vector(int capacity) {
        this(capacity, 0);
    }

    public Vector(int capacity, int increment) {
        elementData = new Object[capacity];
        capacityIncrement = increment;
    }

    private void check(int i) {
        if (i < 0 || i >= elementCount) throw new ArrayIndexOutOfBoundsException(i + " >= " + elementCount);
    }

    public synchronized void ensureCapacity(int n) {
        if (n <= elementData.length) return;
        int size = capacityIncrement > 0 ? elementData.length + capacityIncrement : elementData.length * 2;
        Object[] a = new Object[Math.max(size, n)];
        System.arraycopy(elementData, 0, a, 0, elementCount);
        elementData = a;
    }

    public synchronized void trimToSize() {
        Object[] a = new Object[elementCount];
        System.arraycopy(elementData, 0, a, 0, elementCount);
        elementData = a;
    }

    public synchronized void setSize(int n) {
        ensureCapacity(n);
        for (int i = n; i < elementCount; i++) elementData[i] = null;
        elementCount = n;
    }

    public int capacity() {
        return elementData.length;
    }

    public int size() {
        return elementCount;
    }

    public boolean isEmpty() {
        return elementCount == 0;
    }

    public synchronized E elementAt(int i) {
        check(i);
        return (E) elementData[i];
    }

    public synchronized E firstElement() {
        if (elementCount == 0) throw new NoSuchElementException();
        return (E) elementData[0];
    }

    public synchronized E lastElement() {
        if (elementCount == 0) throw new NoSuchElementException();
        return (E) elementData[elementCount - 1];
    }

    public synchronized void setElementAt(E e, int i) {
        check(i);
        elementData[i] = e;
    }

    public synchronized void addElement(E e) {
        ensureCapacity(elementCount + 1);
        elementData[elementCount++] = e;
    }

    public synchronized void insertElementAt(E e, int i) {
        if (i < 0 || i > elementCount) throw new ArrayIndexOutOfBoundsException(i);
        ensureCapacity(elementCount + 1);
        System.arraycopy(elementData, i, elementData, i + 1, elementCount - i);
        elementData[i] = e;
        elementCount++;
    }

    public synchronized void removeElementAt(int i) {
        check(i);
        System.arraycopy(elementData, i + 1, elementData, i, elementCount - i - 1);
        elementData[--elementCount] = null;
    }

    public synchronized boolean removeElement(Object o) {
        int i = indexOf(o);
        if (i < 0) return false;
        removeElementAt(i);
        return true;
    }

    public synchronized void removeAllElements() {
        for (int i = 0; i < elementCount; i++) elementData[i] = null;
        elementCount = 0;
    }

    public boolean contains(Object o) {
        return indexOf(o) >= 0;
    }

    public int indexOf(Object o) {
        return indexOf(o, 0);
    }

    public synchronized int indexOf(Object o, int from) {
        for (int i = from; i < elementCount; i++) {
            if (o == null ? elementData[i] == null : o.equals(elementData[i])) return i;
        }
        return -1;
    }

    public int lastIndexOf(Object o) {
        return lastIndexOf(o, elementCount - 1);
    }

    public synchronized int lastIndexOf(Object o, int from) {
        for (int i = from; i >= 0; i--) {
            if (o == null ? elementData[i] == null : o.equals(elementData[i])) return i;
        }
        return -1;
    }

    public synchronized void copyInto(Object[] a) {
        System.arraycopy(elementData, 0, a, 0, elementCount);
    }

    public Enumeration<E> elements() {
        return new Enumeration<E>() {
            private int at;

            public boolean hasMoreElements() {
                return at < elementCount;
            }

            public E nextElement() {
                if (at >= elementCount) throw new NoSuchElementException();
                return (E) elementData[at++];
            }
        };
    }

    public synchronized String toString() {
        StringBuffer b = new StringBuffer("[");
        for (int i = 0; i < elementCount; i++) {
            if (i > 0) b.append(", ");
            b.append(elementData[i]);
        }
        return b.append("]").toString();
    }
}
