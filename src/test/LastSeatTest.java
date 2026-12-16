package test;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

/*
 * Proves that two students can't take the last seat.
 * Creates a course with ONLY 1 seat and 10 students, then 10 threads
 * (10 clients) press "Register" at the same moment. Only 1 must succeed.
 * The server must be running first.
 */
public class LastSeatTest {
    static int successCount = 0;

    // a tiny client: one socket per user
    static String send(DataOutputStream out, DataInputStream in, String request) throws IOException {
        out.writeUTF(request);
        return in.readUTF();
    }

    public static void main(String[] args) throws Exception {
        String tag = "test" + (System.currentTimeMillis() % 100000);

        // 1) admin creates the course and 10 students
        Socket adminSocket = new Socket("localhost", 5050);
        DataOutputStream aOut = new DataOutputStream(adminSocket.getOutputStream());
        DataInputStream aIn = new DataInputStream(adminSocket.getInputStream());
        send(aOut, aIn, "LOGIN;admin;1234");
        send(aOut, aIn, "ADD_COURSE;" + tag + ";test;Test;;1;0");
        String courseId = send(aOut, aIn, "GET_COURSES;" + tag).split("\n")[1].split(";")[0];
        for (int i = 0; i < 10; i++) {
            send(aOut, aIn, "ADD_STUDENT;" + tag + "_" + i + ";1234;Test Student " + i + ";" + tag + i + "@test.com;Test;1");
        }
        System.out.println("Course " + courseId + " has 1 seat. 10 students will try to register at the same time...\n");

        // 2) 10 threads register at the same time
        Thread[] threads = new Thread[10];
        for (int i = 0; i < 10; i++) {
            String username = tag + "_" + i;
            threads[i] = new Thread(() -> {
                try (Socket s = new Socket("localhost", 5050)) {
                    DataOutputStream out = new DataOutputStream(s.getOutputStream());
                    DataInputStream in = new DataInputStream(s.getInputStream());
                    send(out, in, "LOGIN;" + username + ";1234");
                    String reply = send(out, in, "REGISTER_COURSE;" + courseId);
                    System.out.println(username + " -> " + reply);
                    if (reply.startsWith("OK")) {
                        synchronized (LastSeatTest.class) { successCount++; }
                    }
                } catch (IOException e) {
                    System.out.println(username + " -> error " + e.getMessage());
                }
            });
        }
        for (Thread t : threads) t.start();
        for (Thread t : threads) t.join();   // wait for all of them

        System.out.println();
        if (successCount == 1) System.out.println("PASS: only 1 student got the last seat");
        else System.out.println("FAIL: " + successCount + " students got the seat!");

        // 3) clean up the test data
        send(aOut, aIn, "DELETE_COURSE;" + courseId);
        for (String line : send(aOut, aIn, "GET_STUDENTS").split("\n")) {
            String[] p = line.split(";");
            if (p.length > 1 && p[1].startsWith(tag + "_")) send(aOut, aIn, "DELETE_USER;" + p[0]);
        }
        adminSocket.close();
        System.out.println("Test data deleted");
    }
}
