package javax.microedition.io;

public interface HttpConnection extends ContentConnection {
    int HTTP_OK = 200;
    int HTTP_BAD_REQUEST = 400;
    int HTTP_UNAUTHORIZED = 401;
    int HTTP_NOT_FOUND = 404;
    int HTTP_FORBIDDEN = 403;

    String getURL();
    String getProtocol();
    String getHost();
    String getFile();
    String getRef();
    String getQuery();
    int getPort();
    String getRequestMethod();
    void setRequestMethod(String method);
    String getRequestProperty(String key);
    void setRequestProperty(String key, String value);
    int getResponseCode();
    String getResponseMessage();

    default long getDate() { return 0L; }
    default long getExpiration() { return 0L; }
    default long getLastModified() { return 0L; }
    default String getHeaderField(String name) { return null; }
    default String getHeaderField(int n) { return null; }
    default String getHeaderFieldKey(int n) { return null; }
    default void close() throws java.io.IOException { }
}
