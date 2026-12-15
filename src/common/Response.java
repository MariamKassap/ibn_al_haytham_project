package common;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * A message from server to client: a status, a human-readable message and a table of rows.
 * Any query result (courses, grades, users...) fits in "rows", each row being an array of strings.
 *
 * Wire format:
 *   writeUTF(status)        "OK" or "ERROR"
 *   writeUTF(message)
 *   writeInt(rowCount)
 *   for each row: writeInt(columnCount) then writeUTF(value) for each column
 */
public class Response {
    private final String status;
    private final String message;
    private final List<String[]> rows;

    public Response(String status, String message, List<String[]> rows) {
        this.status = status;
        this.message = message == null ? "" : message;
        this.rows = rows == null ? new ArrayList<>() : rows;
    }

    public static Response ok(String message)                   { return new Response(Protocol.OK, message, null); }
    public static Response ok(String message, List<String[]> r) { return new Response(Protocol.OK, message, r); }
    public static Response error(String message)                { return new Response(Protocol.ERROR, message, null); }

    public boolean isOk()          { return Protocol.OK.equals(status); }
    public String getMessage()     { return message; }
    public List<String[]> getRows() { return rows; }
    public String[] firstRow()     { return rows.isEmpty() ? new String[0] : rows.get(0); }

    public void writeTo(DataOutputStream out) throws IOException {
        out.writeUTF(status);
        out.writeUTF(message);
        out.writeInt(rows.size());
        for (String[] row : rows) {
            out.writeInt(row.length);
            for (String v : row) out.writeUTF(v == null ? "" : v);
        }
        out.flush();
    }

    public static Response readFrom(DataInputStream in) throws IOException {
        String status = in.readUTF();
        String message = in.readUTF();
        int n = in.readInt();
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String[] row = new String[in.readInt()];
            for (int j = 0; j < row.length; j++) row[j] = in.readUTF();
            rows.add(row);
        }
        return new Response(status, message, rows);
    }
}
