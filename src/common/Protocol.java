package common;

/**
 * The "contract" between client and server: the name of every operation.
 * Both sides use these constants, so a typo becomes a compile error instead of a runtime bug.
 */
public final class Protocol {
    private Protocol() {}

    /** Default server port (5000 is used by Windows on some PCs). Must match server.port in db.properties. */
    public static final int DEFAULT_PORT = 5050;

    // ----- everyone -----
    public static final String LOGIN           = "LOGIN";           // args: username, password
    public static final String LOGOUT          = "LOGOUT";
    public static final String GET_PROFILE     = "GET_PROFILE";
    public static final String UPDATE_PROFILE  = "UPDATE_PROFILE";  // args: email
    public static final String CHANGE_PASSWORD = "CHANGE_PASSWORD"; // args: oldPassword, newPassword
    public static final String GET_COURSES     = "GET_COURSES";     // args: searchText (may be "")
    public static final String COURSE_DETAILS  = "COURSE_DETAILS";  // args: courseId

    // ----- student -----
    public static final String REGISTER_COURSE = "REGISTER_COURSE"; // args: courseId
    public static final String DROP_COURSE     = "DROP_COURSE";     // args: courseId
    public static final String MY_COURSES      = "MY_COURSES";
    public static final String VIEW_GRADES     = "VIEW_GRADES";

    // ----- instructor -----
    public static final String TEACHING_COURSES = "TEACHING_COURSES";
    public static final String CLASS_LIST       = "CLASS_LIST";     // args: courseId
    public static final String UPDATE_GRADE     = "UPDATE_GRADE";   // args: enrollmentId, grade, remarks

    // ----- admin -----
    public static final String LIST_USERS        = "LIST_USERS";    // args: role
    public static final String ADD_USER          = "ADD_USER";      // args: username, password, fullName, email, role, department, academicYear
    public static final String UPDATE_USER       = "UPDATE_USER";   // args: userId, fullName, email, department, academicYear, newPassword("" = keep)
    public static final String DELETE_USER       = "DELETE_USER";   // args: userId
    public static final String LIST_INSTRUCTORS  = "LIST_INSTRUCTORS";
    public static final String ADD_COURSE        = "ADD_COURSE";    // args: name, description, department, schedule, capacity, instructorId("" = none)
    public static final String UPDATE_COURSE     = "UPDATE_COURSE"; // args: courseId + same as ADD_COURSE
    public static final String DELETE_COURSE     = "DELETE_COURSE"; // args: courseId
    public static final String ASSIGN_INSTRUCTOR = "ASSIGN_INSTRUCTOR"; // args: courseId, instructorId
    public static final String REPORT_SUMMARY    = "REPORT_SUMMARY";
    public static final String CONNECTED_USERS   = "CONNECTED_USERS";   // bonus
    public static final String AUDIT_LOG         = "AUDIT_LOG";         // bonus

    // ----- response status -----
    public static final String OK    = "OK";
    public static final String ERROR = "ERROR";
}
