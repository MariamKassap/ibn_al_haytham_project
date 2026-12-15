package test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import common.Protocol;
import common.Request;
import common.Response;

/**
 * Proves the "last seat" protection works.
 *
 * 1) As admin: create a course with capacity 1 and 10 new students.
 * 2) 10 threads, each a separate client, log in and wait at a "starting gate" (CountDownLatch).
 * 3) Open the gate: all 10 send REGISTER_COURSE at the same moment.
 * 4) Exactly ONE must succeed. Then everything is cleaned up.
 *
 * Run the server first.
 */
public class LastSeatTest {
    private static final int STUDENTS = 10;

    public static void main(String[] args) throws Exception {
        String tag = "t" + (System.currentTimeMillis() % 100000);
        try (Client admin = new Client()) {
            admin.ok(new Request(Protocol.LOGIN, "admin", "1234"));

            // --- setup ---
            admin.ok(new Request(Protocol.ADD_COURSE, "LastSeat-" + tag, "test", "Test", "", "1", ""));
            String courseId = find(admin.ok(new Request(Protocol.GET_COURSES, "LastSeat-" + tag)).getRows(), 1, "LastSeat-" + tag);
            for (int i = 0; i < STUDENTS; i++) {
                admin.ok(new Request(Protocol.ADD_USER, tag + "_" + i, "1234", "Test Student " + i, "", "STUDENT", "Test", "1"));
            }
            System.out.println("Course #" + courseId + " (capacity 1) and " + STUDENTS + " students created.");

            // --- the race ---
            CountDownLatch ready = new CountDownLatch(STUDENTS);
            CountDownLatch gate = new CountDownLatch(1);
            AtomicInteger successes = new AtomicInteger();   // thread-safe counter
            ExecutorService pool = Executors.newFixedThreadPool(STUDENTS);

            for (int i = 0; i < STUDENTS; i++) {
                final String username = tag + "_" + i;
                pool.execute(() -> {
                    try (Client c = new Client()) {
                        c.ok(new Request(Protocol.LOGIN, username, "1234"));
                        ready.countDown();
                        gate.await();                              // everybody waits here...
                        Response r = c.send(new Request(Protocol.REGISTER_COURSE, courseId));
                        System.out.println(username + ": " + (r.isOk() ? "OK  " : "FAIL") + " - " + r.getMessage());
                        if (r.isOk()) successes.incrementAndGet();
                    } catch (Exception e) {
                        System.out.println(username + ": exception " + e.getMessage());
                    }
                });
            }
            ready.await();
            gate.countDown();                                       // ...GO!
            pool.shutdown();
            pool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS);

            System.out.println();
            System.out.println(successes.get() == 1
                    ? "PASS: exactly 1 of " + STUDENTS + " students got the last seat."
                    : "FAIL: " + successes.get() + " students registered in a course of capacity 1!");

            // --- cleanup ---
            admin.ok(new Request(Protocol.DELETE_COURSE, courseId));
            for (String[] u : admin.ok(new Request(Protocol.LIST_USERS, "STUDENT")).getRows()) {
                if (u[1].startsWith(tag + "_")) admin.ok(new Request(Protocol.DELETE_USER, u[0]));
            }
            System.out.println("Test data removed.");
        }
    }

    private static String find(List<String[]> rows, int col, String value) {
        for (String[] r : rows) if (r[col].equals(value)) return r[0];
        throw new IllegalStateException(value + " not found");
    }

    /** Minimal client: one socket per simulated user. */
    private static class Client implements AutoCloseable {
        private final Socket socket = new Socket("localhost", Protocol.DEFAULT_PORT);
        private final DataInputStream in = new DataInputStream(socket.getInputStream());
        private final DataOutputStream out = new DataOutputStream(socket.getOutputStream());

        Client() throws IOException {}

        Response send(Request r) throws IOException {
            r.writeTo(out);
            return Response.readFrom(in);
        }

        Response ok(Request r) throws IOException {
            Response res = send(r);
            if (!res.isOk()) throw new IllegalStateException(r.getCommand() + " failed: " + res.getMessage());
            return res;
        }

        @Override
        public void close() throws IOException { socket.close(); }
    }
}
