package javax.microedition.io;

import java.io.IOException;

public interface HttpConnection extends ContentConnection {
    String GET = "GET";
    String POST = "POST";
    String HEAD = "HEAD";
    int HTTP_OK = 200;

    int getResponseCode() throws IOException;

    String getResponseMessage() throws IOException;

    String getHeaderField(String name) throws IOException;

    String getHeaderField(int n) throws IOException;

    String getHeaderFieldKey(int n) throws IOException;

    void setRequestMethod(String m) throws IOException;

    void setRequestProperty(String k, String v) throws IOException;

    String getRequestMethod();

    String getRequestProperty(String k);

    String getURL();
}
