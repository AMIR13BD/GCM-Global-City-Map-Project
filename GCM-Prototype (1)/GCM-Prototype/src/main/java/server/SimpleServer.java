package server;

import common.protocol.Request;
import common.protocol.Response;

import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

public class SimpleServer {

    private static final int DEFAULT_PORT = 55555;
    private final RequestHandler handler = new RequestHandler();

    public void start(int port) {
        System.out.println("Server starting on port " + port + " (bind 0.0.0.0)...");

        try (ServerSocket serverSocket = new ServerSocket()) {

            // IMPORTANT: listen on ALL network interfaces (WiFi + Radmin VPN)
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

    private void handleClient(Socket socket) {
        ObjectOutputStream out = null;
        ObjectInputStream in = null;

        try {
            // Output stream FIRST
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();

            // Then input stream
            in = new ObjectInputStream(socket.getInputStream());

            while (true) {
                Object obj;
                try {
                    obj = in.readObject();
                } catch (EOFException eof) {
                    System.out.println("Client disconnected: " + socket.getRemoteSocketAddress());
                    break;
                }

                if (!(obj instanceof Request req)) {
                    System.err.println("Received invalid object: " +

                            (obj == null ? "null" : obj.getClass().getName()));
                    continue;
                }

                System.out.println("Received request: " + req);

                Response res = handler.handle(req);

                out.writeObject(res);
                out.flush();

                System.out.println("Sent response: " + res);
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
            } catch (NumberFormatException ignored) {
                System.err.println("Invalid port argument '" + args[0] + "', using default " + DEFAULT_PORT);
                port = DEFAULT_PORT;
            }
        }
        new SimpleServer().start(port);
    }
}