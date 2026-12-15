package client;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

import common.Request;
import common.Response;

/**
 * The client's ONLY way to talk to the server (it never touches the database).
 * One socket for the whole app (Singleton pattern).
 *
 * send() is synchronized: if two background tasks send at the same time, their bytes
 * would mix on the socket. synchronized makes them take turns: send request -> read reply.
 */
public final class ServerConnection {
    private static final ServerConnection INSTANCE = new ServerConnection();

    private String host = "localhost";
    private int port = common.Protocol.DEFAULT_PORT;
    private Socket socket;
    private DataInputStream in;
    private DataOutputStream out;

    private ServerConnection() {}

    public static ServerConnection get() { return INSTANCE; }

    public synchronized void setServer(String host, int port) {
        if (!host.equals(this.host) || port != this.port) close();
        this.host = host;
        this.port = port;
    }

    /** Sends a request and waits for the response. NEVER call this on the JavaFX thread (use Async). */
    public synchronized Response send(Request request) throws IOException {
        if (socket == null || socket.isClosed()) connect();
        try {
            request.writeTo(out);
            return Response.readFrom(in);
        } catch (IOException e) {
            close();   // connection is broken; the next send() will try to reconnect
            throw new IOException("Lost connection to the server (" + e.getMessage() + ")", e);
        }
    }

    private void connect() throws IOException {
        try {
            socket = new Socket(host, port);
            socket.setSoTimeout(15000);   // don't wait forever if the server hangs
            in = new DataInputStream(socket.getInputStream());
            out = new DataOutputStream(socket.getOutputStream());
        } catch (IOException e) {
            close();
            throw new IOException("Cannot connect to the server at " + host + ":" + port + ". Is it running?", e);
        }
    }

    public synchronized void close() {
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        socket = null;
    }
}
