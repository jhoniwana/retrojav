package javax.microedition.media;

/**
 * Player MMAPI con estados UNREALIZED/REALIZED/PREFETCHED/STARTED.
 */
public interface Player extends Controllable {
    int UNREALIZED = 100;
    int REALIZED = 200;
    int PREFETCHED = 300;
    int STARTED = 400;
    int CLOSED = 0;

    void realize() throws MediaException;

    void prefetch() throws MediaException;

    void start() throws MediaException;

    void stop() throws MediaException;

    void deallocate();

    void close();

    long setMediaTime(long now) throws MediaException;

    long getMediaTime();

    long getDuration();

    void setLoopCount(int count);

    int getState();

    void addPlayerListener(PlayerListener playerListener) throws MediaException;

    void removePlayerListener(PlayerListener playerListener);

    String getContentType();
}
