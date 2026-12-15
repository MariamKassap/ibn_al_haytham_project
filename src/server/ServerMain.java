package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import server.db.DBConnection;

/**
 * Entry point of the server.
 *
 *   main thread:  accept() -> waits for a client -> gives the socket to the thread pool -> waits again
 *   pool threads: each runs one ClientHandler, talking to one client until it disconnects
 *
 * So 10 clients = 10 handlers running at the same time, and the main thread is always free to accept more.
 */
public class ServerMain {

    /** Thread pool: reuses threads instead of creating a new one for every client. */
    private static final ExecutorService POOL = Executors.newFixedThreadPool(50);

    /**
     * Handlers that are currently connected (BONUS: "display connected users").
     * Many threads add/remove at the same time, so we need a thread-safe set.
     */
    private static final Set<ClientHandler> CONNECTED = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) {
        int port = Integer.parseInt(DBConnection.config("server.port", String.valueOf(common.Protocol.DEFAULT_PORT)));

        // Fail early with a clear message if the database is not reachable.
        try (var c = DBConnection.get()) {
            System.out.println("Database connection OK");
        } catch (Exception e) {
            System.err.println("WARNING: cannot connect to the database: " + e.getMessage());
            System.err.println("Check db.properties, that MySQL is running and that schema.sql was executed.");
        }

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Server listening on port " + port + " ...");
            while (true) {
                Socket socket = serverSocket.accept();          // blocks until a client connects
                System.out.println("Client connected: " + socket.getRemoteSocketAddress());
                ClientHandler handler = new ClientHandler(socket);
                CONNECTED.add(handler);
                POOL.execute(handler);                          // handle it on another thread
            }
        } catch (IOException e) {
            System.err.println("Server stopped: " + e.getMessage());
        } finally {
            POOL.shutdown();
        }
    }

    static void removeClient(ClientHandler handler) {
        CONNECTED.remove(handler);
    }

    /** [username/name, role, address] of every logged-in client. */
    static List<String[]> connectedUsers() {
        List<String[]> rows = new ArrayList<>();
        for (ClientHandler h : CONNECTED) {
            if (h.isLoggedIn()) rows.add(new String[] { h.getFullName(), h.getRole(), h.getAddress() });
        }
        return rows;
    }
}
