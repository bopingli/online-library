import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final Library library;

    public ClientHandler(Socket socket, Library library) {
        this.socket = socket;
        this.library = library;
    }

    @Override
    public void run() {
        String loggedInUser = null;

        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {

            out.println("OK|Connected");

            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.split("\\|", -1);
                String command = parts[0].trim().toUpperCase();

                if ("LOGIN".equals(command)) {
                        String username = parts.length > 1 ? parts[1] : "";
                        String password = parts.length > 2 ? parts[2] : "";
                        Library.Result loginResult = library.login(username, password);
                        if (loginResult.ok()) {
                            loggedInUser = username.trim();
                        }
                        sendResult(out, loginResult);
                } else if ("LIST".equals(command)) {
                        if (!isLoggedIn(out, loggedInUser)) {
                            continue;
                        }
                        sendItems(out, library.listItems());
                } else if ("SEARCH".equals(command)) {
                        if (!isLoggedIn(out, loggedInUser)) {
                            continue;
                        }
                        String query = parts.length > 1 ? parts[1] : "";
                        sendItems(out, library.searchItems(query));
                } else if ("MY_ITEMS".equals(command)) {
                        if (!isLoggedIn(out, loggedInUser)) {
                            continue;
                        }
                        sendItems(out, library.memberItems(loggedInUser));
                } else if ("BORROW".equals(command)) {
                        if (!isLoggedIn(out, loggedInUser)) {
                            continue;
                        }
                        String itemId = parts.length > 1 ? parts[1] : "";
                        sendResult(out, library.borrow(loggedInUser, itemId));
                } else if ("RETURN".equals(command)) {
                        if (!isLoggedIn(out, loggedInUser)) {
                            continue;
                        }
                        String itemId = parts.length > 1 ? parts[1] : "";
                        sendResult(out, library.returnItem(loggedInUser, itemId));
                } else if ("LOGOUT".equals(command)) {
                        loggedInUser = null;
                        out.println("OK|Logged out");
                } else if ("QUIT".equals(command)) {
                        out.println("OK|Goodbye");
                        return;
                } else {
                    out.println("ERR|Unknown command");
                }
            }
        } catch (IOException e) {
            System.out.println("Client disconnected: " + e.getMessage());
        } finally {
            closeQuietly();
        }
    }

    private boolean isLoggedIn(PrintWriter out, String loggedInUser) {
        if (loggedInUser == null || loggedInUser.trim().isEmpty()) {
            out.println("ERR|Please login first");
            return false;
        }
        return true;
    }

    private void sendResult(PrintWriter out, Library.Result result) {
        out.println((result.ok() ? "OK|" : "ERR|") + sanitize(result.message()));
    }

    private void sendItems(PrintWriter out, List<Library.ItemView> items) {
        out.println("OK|ITEMS|" + items.size());
        for (Library.ItemView item : items) {
            out.println(String.join("|",
                    "ITEM",
                    sanitize(item.getId()),
                    sanitize(item.getType()),
                    sanitize(item.getTitle()),
                    sanitize(item.getAuthor()),
                    String.valueOf(item.getPages()),
                    sanitize(item.getSummary()),
                    String.valueOf(item.getAvailableCopies()),
                    String.valueOf(item.getTotalCopies())));
        }
        out.println("END");
    }

    private String sanitize(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("|", "/").replace("\n", " ").replace("\r", " ");
    }

    private void closeQuietly() {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
