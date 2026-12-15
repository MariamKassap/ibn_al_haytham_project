package common;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A message from client to server.
 *
 * Wire format (DataOutputStream):
 *   writeUTF(command)
 *   writeInt(number of args)
 *   writeUTF(arg) ... for every arg
 */
public class Request {
    private final String command;
    private final List<String> args;

    public Request(String command, String... args) {
        this.command = command;
        this.args = new ArrayList<>(Arrays.asList(args));
    }

    public String getCommand() { return command; }
    public int argCount()      { return args.size(); }

    /** Read argument number i; a missing argument is an error the server reports to the client. */
    public String arg(int i) {
        if (i >= args.size()) throw new IllegalArgumentException("Missing argument #" + (i + 1) + " for " + command);
        return args.get(i);
    }

    public int intArg(int i) {
        try {
            return Integer.parseInt(arg(i).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Argument #" + (i + 1) + " must be a number");
        }
    }

    public void writeTo(DataOutputStream out) throws IOException {
        out.writeUTF(command);
        out.writeInt(args.size());
        for (String a : args) out.writeUTF(a == null ? "" : a);
        out.flush();
    }

    public static Request readFrom(DataInputStream in) throws IOException {
        String command = in.readUTF();
        int n = in.readInt();
        if (n < 0 || n > 100) throw new IOException("Bad request: too many arguments");
        String[] args = new String[n];
        for (int i = 0; i < n; i++) args[i] = in.readUTF();
        return new Request(command, args);
    }

    @Override
    public String toString() {
        // never print passwords in logs
        if (command.equals(Protocol.LOGIN) || command.equals(Protocol.CHANGE_PASSWORD)) return command + " [hidden]";
        return command + " " + args;
    }
}
