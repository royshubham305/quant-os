package java.util;

public class Stack<E> extends Vector<E> {
    public E push(E e) {
        addElement(e);
        return e;
    }

    public synchronized E pop() {
        E e = peek();
        removeElementAt(elementCount - 1);
        return e;
    }

    public synchronized E peek() {
        if (elementCount == 0) throw new EmptyStackException();
        return (E) elementData[elementCount - 1];
    }

    public boolean empty() {
        return elementCount == 0;
    }

    public synchronized int search(Object o) {
        int i = lastIndexOf(o);
        return i < 0 ? -1 : elementCount - i;
    }
}
