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
                            Role role = library.roleOf(loggedInUser);
                            out.println("OK|" + sanitize(loginResult.message()) + "|" + role.name());
                        } else {
                            sendResult(out, loginResult);
                        }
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
                } else if ("ADD_ITEM".equals(command)) {
                        if (!isLibrarian(out, loggedInUser)) {
                            continue;
                        }
                        if (parts.length < 7) {
                            out.println("ERR|Usage: ADD_ITEM|type|title|author|pages|summary|copies");
                            continue;
                        }
                        sendResult(out, library.addItem(parts[1], parts[2], parts[3],
                                parseInt(parts[4], 0), parts[5], parseInt(parts[6], 1)));
                } else if ("REMOVE_ITEM".equals(command)) {
                        if (!isLibrarian(out, loggedInUser)) {
                            continue;
                        }
                        String itemId = parts.length > 1 ? parts[1] : "";
                        sendResult(out, library.removeItem(itemId));
                } else if ("LOANS".equals(command)) {
                        if (!isLibrarian(out, loggedInUser)) {
                            continue;
                        }
                        List<String[]> loans = library.loans();
                        out.println("OK|LOANS|" + loans.size());
                        for (String[] loan : loans) {
                            out.println("LOAN|" + sanitize(loan[0]) + "|" + sanitize(loan[1]) + "|" + sanitize(loan[2]));
                        }
                        out.println("END");
                } else if ("SET_ROLE".equals(command)) {
                        if (!isLibrarian(out, loggedInUser)) {
                            continue;
                        }
                        String target = parts.length > 1 ? parts[1] : "";
                        String role = parts.length > 2 ? parts[2] : "";
                        sendResult(out, library.setRole(loggedInUser, target, role));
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

    private boolean isLibrarian(PrintWriter out, String loggedInUser) {
        if (!isLoggedIn(out, loggedInUser)) {
            return false;
        }
        if (!library.isLibrarian(loggedInUser)) {
            out.println("ERR|Librarians only");
            return false;
        }
        return true;
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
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
