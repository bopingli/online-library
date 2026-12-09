import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public class LibraryClientConnection {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;

    public void connect(String host, int port) throws IOException {
        close();
        socket = new Socket(host, port);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        out = new PrintWriter(socket.getOutputStream(), true);
        in.readLine();
    }

    /** Logs in. On success the reply's role is "MEMBER" or "LIBRARIAN". */
    public Response login(String username, String password) throws IOException {
        out.println("LOGIN|" + safe(username) + "|" + safe(password));
        String line = in.readLine();
        if (line == null) {
            throw new IOException("Server closed connection");
        }
        String[] parts = line.split("\\|", -1);
        boolean ok = "OK".equals(parts[0]);
        String message = parts.length > 1 ? parts[1] : "";
        String role = ok && parts.length > 2 ? parts[2] : "MEMBER";
        return new Response(ok, message, role);
    }

    public Response addItem(String type, String title, String author, int pages, String summary, int copies)
            throws IOException {
        out.println(String.join("|", "ADD_ITEM", safe(type), safe(title), safe(author),
                String.valueOf(pages), safe(summary), String.valueOf(copies)));
        return readStatus();
    }

    public Response removeItem(String itemId) throws IOException {
        out.println("REMOVE_ITEM|" + safe(itemId));
        return readStatus();
    }

    public Response setRole(String username, String role) throws IOException {
        out.println("SET_ROLE|" + safe(username) + "|" + safe(role));
        return readStatus();
    }

    /** Every checked-out copy as {itemId, title, username}. */
    public List<String[]> loans() throws IOException {
        out.println("LOANS");
        String header = in.readLine();
        if (header == null) {
            throw new IOException("Server closed connection");
        }
        String[] headerParts = header.split("\\|", -1);
        if (headerParts.length < 2 || !"OK".equals(headerParts[0]) || !"LOANS".equals(headerParts[1])) {
            throw new IOException(headerParts.length > 1 ? headerParts[1] : "Unexpected response");
        }
        List<String[]> rows = new ArrayList<>();
        while (true) {
            String line = in.readLine();
            if (line == null) {
                throw new IOException("Server closed connection");
            }
            if ("END".equals(line)) {
                break;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length >= 4 && "LOAN".equals(parts[0])) {
                rows.add(new String[] {parts[1], parts[2], parts[3]});
            }
        }
        return rows;
    }

    public List<ItemRow> listItems() throws IOException {
        out.println("LIST");
        return readItems();
    }

    public List<ItemRow> searchItems(String query) throws IOException {
        out.println("SEARCH|" + safe(query));
        return readItems();
    }

    public List<ItemRow> myItems() throws IOException {
        out.println("MY_ITEMS");
        return readItems();
    }

    public Response borrow(String itemId) throws IOException {
        out.println("BORROW|" + safe(itemId));
        return readStatus();
    }

    public Response returnItem(String itemId) throws IOException {
        out.println("RETURN|" + safe(itemId));
        return readStatus();
    }

    public Response logout() throws IOException {
        out.println("LOGOUT");
        return readStatus();
    }

    public void quit() {
        try {
            if (out != null) {
                out.println("QUIT");
                in.readLine();
            }
        } catch (Exception ignored) {
        } finally {
            close();
        }
    }

    public void close() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        } finally {
            socket = null;
            in = null;
            out = null;
        }
    }

    private Response readStatus() throws IOException {
        String line = in.readLine();
        if (line == null) {
            throw new IOException("Server closed connection");
        }

        String[] parts = line.split("\\|", 2);
        boolean ok = "OK".equals(parts[0]);
        String message = parts.length > 1 ? parts[1] : "";
        return new Response(ok, message);
    }

    private List<ItemRow> readItems() throws IOException {
        String header = in.readLine();
        if (header == null) {
            throw new IOException("Server closed connection");
        }

        String[] headerParts = header.split("\\|", -1);
        if (headerParts.length < 2 || !"OK".equals(headerParts[0]) || !"ITEMS".equals(headerParts[1])) {
            String message = headerParts.length > 1 ? headerParts[1] : "Unexpected response";
            throw new IOException(message);
        }

        List<ItemRow> rows = new ArrayList<>();
        while (true) {
            String line = in.readLine();
            if (line == null) {
                throw new IOException("Server closed connection");
            }
            if ("END".equals(line)) {
                break;
            }

            String[] parts = line.split("\\|", -1);
            if (parts.length < 9 || !"ITEM".equals(parts[0])) {
                continue;
            }

            int pages = parseInt(parts[5]);
            int available = parseInt(parts[7]);
            int total = parseInt(parts[8]);
            rows.add(new ItemRow(parts[1], parts[2], parts[3], parts[4], pages, parts[6], available, total));
        }

        return rows;
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("|", "/").replace("\n", " ").replace("\r", " ");
    }

    public static class Response {
        private final boolean ok;
        private final String message;
        private final String role;

        public Response(boolean ok, String message) {
            this(ok, message, null);
        }

        public Response(boolean ok, String message, String role) {
            this.ok = ok;
            this.message = message;
            this.role = role;
        }

        public String role() {
            return role;
        }

        public boolean ok() {
            return ok;
        }

        public String message() {
            return message;
        }
    }
}
