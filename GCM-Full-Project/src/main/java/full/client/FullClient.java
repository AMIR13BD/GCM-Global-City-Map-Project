package full.client;

import common.protocol.Response;
import full.protocol.FullRequest;
import full.protocol.FullRequestType;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

/**
 * Client for GCM Full Project server. Sends FullRequest, receives Response.
 * Server runs on port 55556 by default (prototype uses 55555).
 */
public class FullClient {

    private final String host;
    private final int port;

    public FullClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public Response send(FullRequest req) throws Exception {
        try (Socket socket = new Socket(host, port);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
            out.writeObject(req);
            out.flush();
            Object obj = in.readObject();
            return (Response) obj;
        }
    }

    /** Example: search catalog (no login required). */
    public static void main(String[] args) {
        String host = args != null && args.length > 0 ? args[0] : "localhost";
        int port = args != null && args.length > 1 ? Integer.parseInt(args[1]) : 55556;
        System.out.println("Connecting to server at " + host + ":" + port + " ...");
        try {
            FullClient client = new FullClient(host, port);
            FullRequest req = new FullRequest(FullRequestType.SEARCH_CATALOG, new full.dto.SearchPayload(""));
            Response res = client.send(req);
            System.out.println("Result: success=" + res.isSuccess());
            System.out.println("Data: " + res.getData());
            if (res.getMessage() != null) System.out.println("Message: " + res.getMessage());
        } catch (Exception e) {
            System.err.println("ERROR: " + e.getMessage());
            System.err.println("Make sure the SERVER is running first (run run-server.bat and leave it open).");
        }
    }
}
