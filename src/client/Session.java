package client;

/** Who is logged in on this client (filled from the LOGIN response). */
public final class Session {
    private Session() {}

    public static int userId;
    public static String role = "";
    public static String fullName = "";
    public static int roleId;   // student_id or instructor_id

    public static void clear() {
        userId = 0; role = ""; fullName = ""; roleId = 0;
    }
}
