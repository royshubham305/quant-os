package java.lang;

public final class Class<T> {
    private Class() {
    }

    public static native Class forName(String name) throws ClassNotFoundException;

    public native String getName();

    public native boolean isInstance(Object o);

    public native boolean isAssignableFrom(Class c);

    public native boolean isInterface();

    public native boolean isArray();

    public native boolean desiredAssertionStatus();

    /* The interpreter runs the no-argument constructor itself. */
    public native Object newInstance() throws InstantiationException, IllegalAccessException;

    private native byte[] resource(String name);

    public java.io.InputStream getResourceAsStream(String name) {
        byte[] data = resource(name);
        return data == null ? null : new java.io.ByteArrayInputStream(data);
    }

    public String toString() {
        return (isInterface() ? "interface " : "class ") + getName();
    }
}
