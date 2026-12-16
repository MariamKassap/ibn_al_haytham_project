package client;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.application.Platform;

// The client's ONLY way to talk to the server (through a socket, never to the database)
public class ClientConnection {
    private static final String HOST = "localhost";
    private static final int PORT = 5050;

    private static Socket socket;
    private static DataInputStream in;
    private static DataOutputStream out;

    // Sends one request and waits for the reply.
    // synchronized: two requests at the same time would mix their bytes on the socket.
    public static synchronized String send(String request) {
        try {
            if (socket == null) {   // first time (or after an error): connect
                socket = new Socket(HOST, PORT);
                in = new DataInputStream(socket.getInputStream());
                out = new DataOutputStream(socket.getOutputStream());
            }
            out.writeUTF(request);
            return in.readUTF();
        } catch (IOException e) {
            close();   // connect again on the next request
            return "ERROR;Cannot reach the server. Is it running?";
        }
    }

    // Same as send(), but on a background thread so the window never freezes.
    // When the reply arrives, Platform.runLater() runs "whenDone" back on the JavaFX thread
    // (only the JavaFX thread is allowed to change the screen).
    public static void sendInBackground(String request, Consumer<String> whenDone) {
        Thread thread = new Thread(() -> {
            String reply = send(request);
            Platform.runLater(() -> whenDone.accept(reply));
        });
        thread.setDaemon(true);   // stops when the app closes
        thread.start();
    }

    // Builds "COMMAND;value1;value2". We remove ";" and new lines from what the user typed
    // because they are our separators.
    public static String makeRequest(String command, String... values) {
        StringBuilder request = new StringBuilder(command);
        for (String value : values) {
            request.append(";").append(value.replace(";", ",").replace("\n", " ").trim());
        }
        return request.toString();
    }

    // ----- reading a reply -----

    public static boolean isOk(String reply) {
        return reply.startsWith("OK");
    }

    // the text after "OK;" or "ERROR;" on the first line
    public static String getMessage(String reply) {
        String firstLine = reply.split("\n")[0];
        return firstLine.substring(firstLine.indexOf(";") + 1);
    }

    // every line after the first one (one object per line)
    public static List<String> getLines(String reply) {
        List<String> lines = new ArrayList<>();
        String[] all = reply.split("\n");
        for (int i = 1; i < all.length; i++) {
            lines.add(all[i]);
        }
        return lines;
    }

    public static synchronized void close() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) { }
        socket = null;
    }
}
