package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    public static final int PORT = 5050;

    // names of the users logged in right now (bonus: "show connected users").
    // Many threads change it at the same time, so it must be a synchronized list.
    public static List<String> onlineUsers = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) {
        // check the database before starting
        try (Connection con = DatabaseConnection.getConnection()) {
            System.out.println("Database connection OK");
        } catch (Exception e) {
            System.out.println("Cannot connect to the database: " + e.getMessage());
            System.out.println("Check db.properties and that schema.sql was executed.");
            return;
        }

        // thread pool: up to 50 clients served at the same time
        ExecutorService pool = Executors.newFixedThreadPool(50);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Server is running on port " + PORT);

            while (true) {
                Socket socket = serverSocket.accept();   // wait for a new client
                System.out.println("New client connected: " + socket.getInetAddress());
                pool.execute(new ClientHandler(socket)); // serve it on its own thread
            }
        } catch (IOException e) {
            System.out.println("Server error: " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }
}
