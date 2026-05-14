package full.server;

import common.protocol.Response;
import full.protocol.FullRequest;
import full.server.db.ApprovalQueueSchema;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.SQLException;

/**
 * GCM Full Project server. Accepts FullRequest and returns Response.
 * Run the GCM-Prototype DB (gcm_proto) and apply full_schema.sql before starting.
 */
public class FullServer {

    private static final int DEFAULT_PORT = 55556;
    private final FullRequestHandler handler = new FullRequestHandler();

    public void start(int port) {
        System.out.println("GCM Full Server starting on port " + port + " (bind 0.0.0.0)...");
        try {
            ApprovalQueueSchema.ensureApprovalQueueTablesAtStartup();
            System.out.println("Approval-queue DB tables verified (city/map requests + purchase notices).");
        } catch (SQLException e) {
            System.err.println("Warning — could not create approval-queue tables (will retry on first use): "
                    + e.getMessage());
        }

        int pushPort = port + ChangeBroadcaster.PUSH_PORT_OFFSET;
        Thread pushThread = new Thread(() -> runPushNotificationServer(pushPort), "gcm-push");
        pushThread.setDaemon(true);
        pushThread.start();

        try (ServerSocket serverSocket = new ServerSocket()) {
            serverSocket.bind(new InetSocketAddress("0.0.0.0", port));

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Client connected: " + clientSocket.getRemoteSocketAddress());
                new Thread(() -> handleClient(clientSocket)).start();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Subscribers stay connected; server broadcasts {@link full.protocol.DataChangedSignal} after mutating RPCs.
     */
    private void runPushNotificationServer(int pushPort) {
        System.out.println("GCM instant-sync push channel on port " + pushPort + " (bind 0.0.0.0) — open LAN firewall for RPC + push.");
        ChangeBroadcaster hub = ChangeBroadcaster.get();
        try (ServerSocket pushSocket = new ServerSocket()) {
            pushSocket.bind(new InetSocketAddress("0.0.0.0", pushPort));
            while (true) {
                Socket s = pushSocket.accept();
                System.out.println("Push subscriber: " + s.getRemoteSocketAddress());
                Thread t = new Thread(() -> holdPushSubscriber(s, hub), "gcm-push-sub");
                t.setDaemon(true);
                t.start();
            }
        } catch (Exception e) {
            System.err.println("Push notification server stopped: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /** Object streams: server creates {@link ObjectOutputStream} first; subscriber creates {@link ObjectInputStream} first. */
    private static void holdPushSubscriber(Socket socket, ChangeBroadcaster hub) {
        ObjectOutputStream out = null;
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            hub.register(out);
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
            while (true) {
                try {
                    in.readObject();
                } catch (EOFException eof) {
                    break;
                }
            }
        } catch (Exception e) {
            System.err.println("Push subscriber ended: " + socket.getRemoteSocketAddress() + " — " + e.getMessage());
        } finally {
            if (out != null) {
                hub.unregister(out);
            }
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void handleClient(Socket socket) {
        ObjectOutputStream out = null;
        ObjectInputStream in = null;

        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());

            while (true) {
                Object obj;
                try {
                    obj = in.readObject();
                } catch (EOFException eof) {
                    System.out.println("Client disconnected: " + socket.getRemoteSocketAddress());
                    break;
                }

                if (!(obj instanceof FullRequest req)) {
                    System.err.println("Received invalid object: " + (obj == null ? "null" : obj.getClass().getName()));
                    continue;
                }

                System.out.println("Received: " + req);
                Response res = handler.handle(req);
                out.writeObject(res);
                out.flush();
                if (res.isSuccess() && PeerRefreshPolicy.triggersPeerRefresh(req.getType())) {
                    ChangeBroadcaster.get().broadcast();
                }
                System.out.println("Sent: " + res);
            }
        } catch (Exception e) {
            System.err.println("Error handling client " + socket.getRemoteSocketAddress());
            e.printStackTrace();
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            try { if (out != null) out.close(); } catch (Exception ignored) {}
            try { socket.close(); } catch (Exception ignored) {}
        }
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args != null && args.length >= 1) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port, using " + DEFAULT_PORT);
            }
        }
        new FullServer().start(port);
    }
}
