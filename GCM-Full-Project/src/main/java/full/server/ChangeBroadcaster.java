package full.server;

import full.protocol.DataChangedSignal;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Multicast a lightweight signal to GUI clients that subscribed on the push port (main + 1).
 */
public final class ChangeBroadcaster {

    /** Push channel = {@code FullServer} port + this offset (default 55556 → 55557). */
    public static final int PUSH_PORT_OFFSET = 1;

    private static final ChangeBroadcaster INSTANCE = new ChangeBroadcaster();

    private final CopyOnWriteArrayList<ObjectOutputStream> subscribers = new CopyOnWriteArrayList<>();

    private ChangeBroadcaster() {}

    public static ChangeBroadcaster get() {
        return INSTANCE;
    }

    public void register(ObjectOutputStream out) {
        subscribers.add(out);
    }

    public void unregister(ObjectOutputStream out) {
        subscribers.remove(out);
    }

    /** Notify all subscribers; dead streams are dropped. */
    public void broadcast() {
        DataChangedSignal signal = DataChangedSignal.PING;
        for (ObjectOutputStream out : subscribers) {
            try {
                synchronized (out) {
                    out.writeObject(signal);
                    out.reset();
                    out.flush();
                }
            } catch (IOException e) {
                subscribers.remove(out);
            }
        }
    }
}
