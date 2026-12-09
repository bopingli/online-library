import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class Library {
    private final Map<String, LibraryItem> itemsById = new HashMap<>();
    private final Map<String, Member> members = new HashMap<>();
    private final Path catalogPath;
    private final Path membersPath;

    public static final String DEFAULT_LIBRARIAN = "librarian";
    public static final String DEFAULT_LIBRARIAN_PASSWORD = "library";

    public Library(String catalogFilePath) {
        this.catalogPath = Paths.get(catalogFilePath);
        Path parent = catalogPath.getParent();
        this.membersPath = parent == null ? Paths.get("members.csv") : parent.resolve("members.csv");
        loadCatalog();
        loadMembers();
    }

    public synchronized Result login(String usernameRaw, String passwordRaw) {
        String username = usernameRaw == null ? "" : usernameRaw.trim();
        String password = passwordRaw == null ? "" : passwordRaw;
        if (username.isEmpty()) {
            return Result.error("Username is required");
        }

        Member member = members.get(username);
        if (member == null) {
            members.put(username, new Member(password, Role.MEMBER));
            saveMembers();
            return Result.ok("Logged in as new member");
        }

        if (!Objects.equals(member.password, password)) {
            return Result.error("Invalid password");
        }

        return Result.ok("Welcome back");
    }

    public synchronized Role roleOf(String username) {
        Member member = members.get(username);
        return member == null ? null : member.role;
    }

    public synchronized boolean isLibrarian(String username) {
        return roleOf(username) == Role.LIBRARIAN;
    }

    /* ---------- librarian-only operations ---------- */

    public synchronized Result addItem(String typeRaw, String titleRaw, String authorRaw,
                                       int pages, String summaryRaw, int copies) {
        String type = clean(typeRaw);
        String title = clean(titleRaw);
        String author = clean(authorRaw);
        String summary = clean(summaryRaw);
        if (type.isEmpty() || title.isEmpty()) {
            return Result.error("Type and title are required");
        }
        if (copies < 1) {
            return Result.error("Copies must be at least 1");
        }
        if (pages < 0) {
            return Result.error("Pages cannot be negative");
        }

        String id = nextId(type);
        itemsById.put(id, new LibraryItem(id, type, title, author, pages, summary, copies, new HashSet<>()));
        saveCatalog();
        return Result.ok("Added " + id + ": " + title);
    }

    public synchronized Result removeItem(String itemIdRaw) {
        String itemId = clean(itemIdRaw);
        LibraryItem item = itemsById.get(itemId);
        if (item == null) {
            return Result.error("Unknown item id: " + itemId);
        }
        if (!item.getBorrowedBy().isEmpty()) {
            return Result.error("Can't remove " + itemId + " while copies are checked out");
        }
        itemsById.remove(itemId);
        saveCatalog();
        return Result.ok("Removed " + itemId + ": " + item.getTitle());
    }

    public synchronized Result setRole(String actingUser, String targetRaw, String roleRaw) {
        String target = clean(targetRaw);
        Role role = Role.parse(roleRaw);
        if (role == null) {
            return Result.error("Role must be MEMBER or LIBRARIAN");
        }
        Member member = members.get(target);
        if (member == null) {
            return Result.error("No member named " + target);
        }
        if (target.equals(actingUser) && role != Role.LIBRARIAN) {
            return Result.error("You can't remove your own librarian role");
        }
        member.role = role;
        saveMembers();
        return Result.ok(target + " is now a " + role.name().toLowerCase());
    }

    /** Every checked-out copy as {itemId, title, username}, sorted by item then user. */
    public synchronized List<String[]> loans() {
        List<String[]> rows = new ArrayList<>();
        for (ItemView view : listItems()) {
            LibraryItem item = itemsById.get(view.getId());
            List<String> users = new ArrayList<>(item.getBorrowedBy());
            users.sort(String::compareTo);
            for (String user : users) {
                rows.add(new String[] {item.getId(), item.getTitle(), user});
            }
        }
        return rows;
    }

    private String nextId(String type) {
        char prefix = Character.toUpperCase(type.charAt(0));
        if (!Character.isLetter(prefix)) {
            prefix = 'X';
        }
        int n = 1;
        while (itemsById.containsKey(prefix + String.valueOf(n))) {
            n++;
        }
        return prefix + String.valueOf(n);
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    public synchronized List<ItemView> listItems() {
        return toSortedViews(itemsById.values());
    }

    public synchronized List<ItemView> searchItems(String queryRaw) {
        String query = queryRaw == null ? "" : queryRaw.trim().toLowerCase();
        if (query.isEmpty()) {
            return listItems();
        }

        List<LibraryItem> filtered = itemsById.values().stream()
                .filter(item -> containsIgnoreCase(item.getId(), query)
                        || containsIgnoreCase(item.getType(), query)
                        || containsIgnoreCase(item.getTitle(), query)
                        || containsIgnoreCase(item.getAuthor(), query)
                        || containsIgnoreCase(item.getSummary(), query))
                .collect(Collectors.toList());

        return toSortedViews(filtered);
    }

    public synchronized List<ItemView> memberItems(String username) {
        List<LibraryItem> mine = itemsById.values().stream()
                .filter(item -> item.getBorrowedBy().contains(username))
                .collect(Collectors.toList());
        return toSortedViews(mine);
    }

    public synchronized Result borrow(String username, String itemIdRaw) {
        String itemId = itemIdRaw == null ? "" : itemIdRaw.trim();
        LibraryItem item = itemsById.get(itemId);
        if (item == null) {
            return Result.error("Unknown item id: " + itemId);
        }

        if (item.getBorrowedBy().contains(username)) {
            return Result.error("You already borrowed this item");
        }

        if (item.getAvailableCopies() <= 0) {
            return Result.error("No copies available");
        }

        item.getBorrowedBy().add(username);
        saveCatalog();
        return Result.ok("Borrowed: " + item.getTitle());
    }

    public synchronized Result returnItem(String username, String itemIdRaw) {
        String itemId = itemIdRaw == null ? "" : itemIdRaw.trim();
        LibraryItem item = itemsById.get(itemId);
        if (item == null) {
            return Result.error("Unknown item id: " + itemId);
        }

        if (!item.getBorrowedBy().contains(username)) {
            return Result.error("You do not have this item checked out");
        }

        item.getBorrowedBy().remove(username);
        saveCatalog();
        return Result.ok("Returned: " + item.getTitle());
    }

    private static boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase().contains(query);
    }

    private List<ItemView> toSortedViews(Iterable<LibraryItem> items) {
        List<ItemView> views = new ArrayList<>();
        for (LibraryItem item : items) {
            views.add(new ItemView(
                    item.getId(),
                    item.getType(),
                    item.getTitle(),
                    item.getAuthor(),
                    item.getPages(),
                    item.getSummary(),
                    item.getAvailableCopies(),
                    item.getTotalCopies()));
        }

        views.sort(Comparator.comparing(ItemView::getId));
        return views;
    }

    private void loadCatalog() {
        try {
            if (Files.notExists(catalogPath)) {
                Files.createDirectories(catalogPath.getParent());
                seedDefaultCatalog();
                return;
            }

            try (BufferedReader reader = Files.newBufferedReader(catalogPath)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }

                    String[] parts = line.split(",", -1);
                    if (parts.length < 8) {
                        continue;
                    }

                    String id = parts[0];
                    String type = parts[1];
                    String title = parts[2];
                    String author = parts[3];
                    int pages = parseIntOrDefault(parts[4], 0);
                    String summary = parts[5];
                    int totalCopies = Math.max(1, parseIntOrDefault(parts[6], 1));
                    Set<String> borrowedBy = new HashSet<>();
                    if (!parts[7].isEmpty()) {
                        borrowedBy.addAll(Arrays.asList(parts[7].split(";")));
                    }

                    itemsById.put(id, new LibraryItem(id, type, title, author, pages, summary, totalCopies, borrowedBy));
                }
            }

            if (itemsById.isEmpty()) {
                seedDefaultCatalog();
            }
        } catch (IOException e) {
            System.out.println("Failed to load catalog: " + e.getMessage());
            if (itemsById.isEmpty()) {
                seedDefaultCatalog();
            }
        }
    }

    private int parseIntOrDefault(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void seedDefaultCatalog() {
        itemsById.clear();
        addDefault(new LibraryItem("B1", "Book", "Clean Code", "Robert Martin", 464,
                "Practical software craftsmanship", 2, new HashSet<>()));
        addDefault(new LibraryItem("B2", "Book", "Design Patterns", "GoF", 395,
                "Classic object oriented patterns", 1, new HashSet<>()));
        addDefault(new LibraryItem("D1", "DVD", "Inception", "Christopher Nolan", 0,
                "Science fiction thriller", 2, new HashSet<>()));
        addDefault(new LibraryItem("A1", "Audiobook", "The Hobbit", "JRR Tolkien", 0,
                "Fantasy adventure", 1, new HashSet<>()));
        addDefault(new LibraryItem("G1", "Game", "Chess Set", "Classic", 0,
                "Strategy board game", 3, new HashSet<>()));
        saveCatalog();
    }

    private void addDefault(LibraryItem item) {
        itemsById.put(item.getId(), item);
    }

    private void saveCatalog() {
        try {
            Files.createDirectories(catalogPath.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(catalogPath)) {
                for (ItemView view : listItems()) {
                    LibraryItem item = itemsById.get(view.getId());
                    String borrowed = String.join(";", item.getBorrowedBy());
                    String row = String.join(",",
                            safeCsv(item.getId()),
                            safeCsv(item.getType()),
                            safeCsv(item.getTitle()),
                            safeCsv(item.getAuthor()),
                            String.valueOf(item.getPages()),
                            safeCsv(item.getSummary()),
                            String.valueOf(item.getTotalCopies()),
                            safeCsv(borrowed));
                    writer.write(row);
                    writer.newLine();
                }
            }
        } catch (IOException e) {
            System.out.println("Failed to save catalog: " + e.getMessage());
        }
    }

    private String safeCsv(String input) {
        if (input == null) {
            return "";
        }
        return input.replace(",", " ").replace("\n", " ").replace("\r", " ");
    }

    private void loadMembers() {
        try {
            if (Files.exists(membersPath)) {
                for (String line : Files.readAllLines(membersPath)) {
                    String[] parts = line.split(",", -1);
                    if (parts.length < 3 || parts[0].trim().isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    Role role = Role.parse(parts[2]);
                    members.put(parts[0].trim(), new Member(parts[1], role == null ? Role.MEMBER : role));
                }
            }
        } catch (IOException e) {
            System.out.println("Failed to load members: " + e.getMessage());
        }

        boolean hasLibrarian = members.values().stream().anyMatch(m -> m.role == Role.LIBRARIAN);
        if (!hasLibrarian) {
            members.put(DEFAULT_LIBRARIAN, new Member(DEFAULT_LIBRARIAN_PASSWORD, Role.LIBRARIAN));
            System.out.println("Created librarian account '" + DEFAULT_LIBRARIAN + "' (password '"
                    + DEFAULT_LIBRARIAN_PASSWORD + "')");
            saveMembers();
        }
    }

    private void saveMembers() {
        try {
            if (membersPath.getParent() != null) {
                Files.createDirectories(membersPath.getParent());
            }
            List<String> names = new ArrayList<>(members.keySet());
            names.sort(String::compareTo);
            try (BufferedWriter writer = Files.newBufferedWriter(membersPath)) {
                for (String name : names) {
                    Member member = members.get(name);
                    writer.write(safeCsv(name) + "," + safeCsv(member.password) + "," + member.role.name());
                    writer.newLine();
                }
            }
        } catch (IOException e) {
            System.out.println("Failed to save members: " + e.getMessage());
        }
    }

    private static class Member {
        private final String password;
        private Role role;

        Member(String password, Role role) {
            this.password = password;
            this.role = role;
        }
    }

    public static class Result {
        private final boolean ok;
        private final String message;

        public Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }

        public boolean ok() {
            return ok;
        }

        public String message() {
            return message;
        }

        public static Result ok(String message) {
            return new Result(true, message);
        }

        public static Result error(String message) {
            return new Result(false, message);
        }
    }

    public static class ItemView {
        private final String id;
        private final String type;
        private final String title;
        private final String author;
        private final int pages;
        private final String summary;
        private final int availableCopies;
        private final int totalCopies;

        public ItemView(
                String id,
                String type,
                String title,
                String author,
                int pages,
                String summary,
                int availableCopies,
                int totalCopies) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.author = author;
            this.pages = pages;
            this.summary = summary;
            this.availableCopies = availableCopies;
            this.totalCopies = totalCopies;
        }

        public String getId() {
            return id;
        }

        public String getType() {
            return type;
        }

        public String getTitle() {
            return title;
        }

        public String getAuthor() {
            return author;
        }

        public int getPages() {
            return pages;
        }

        public String getSummary() {
            return summary;
        }

        public int getAvailableCopies() {
            return availableCopies;
        }

        public int getTotalCopies() {
            return totalCopies;
        }
    }
}
