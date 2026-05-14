package full.client;

import full.protocol.DataChangedSignal;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

/**
 * Long-lived subscription to the server's push port ({@code mainRpcPort + 1}).
 * Runs on a background thread; invokes {@code onPush} on each {@link DataChangedSignal}.
 */
final class PushSyncClient implements Runnable {

    /** Keep in sync with {@code full.server.ChangeBroadcaster#PUSH_PORT_OFFSET}. */
    private static final int PUSH_PORT_OFFSET = 1;

    private final String host;
    private final int pushPort;
    private final Runnable onPush;
    private volatile boolean stop;
    private volatile Socket activeSocket;

    PushSyncClient(String host, int rpcPort, Runnable onPush) {
        this.host = host;
        this.pushPort = rpcPort + PUSH_PORT_OFFSET;
        this.onPush = onPush;
    }

    void requestStop() {
        stop = true;
        Socket s = activeSocket;
        if (s != null) {
            try {
                s.close();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void run() {
        while (!stop) {
            Socket socket = null;
            try {
                socket = new Socket(host, pushPort);
                activeSocket = socket;
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                out.flush();
                while (!stop) {
                    Object o = in.readObject();
                    if (o instanceof DataChangedSignal sig && sig == DataChangedSignal.PING && !stop) {
                        onPush.run();
                    }
                }
            } catch (Exception e) {
                if (stop) {
                    break;
                }
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            } finally {
                activeSocket = null;
                if (socket != null && !socket.isClosed()) {
                    try {
                        socket.close();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }
}
