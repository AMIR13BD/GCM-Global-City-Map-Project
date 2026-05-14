package client;

import common.protocol.Request;
import common.protocol.Response;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class SimpleClient {

    private final String host;
    private final int port;

    public SimpleClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public Response send(Request req) throws Exception {
        try (Socket socket = new Socket(host, port);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {

            out.writeObject(req);
            out.flush();

            Object obj = in.readObject();
            return (Response) obj;
        }
    }
}
