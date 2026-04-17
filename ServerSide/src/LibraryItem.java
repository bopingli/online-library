import java.util.HashSet;
import java.util.Set;

public class LibraryItem {
    private final String id;
    private final String type;
    private final String title;
    private final String author;
    private final int pages;
    private final String summary;
    private final int totalCopies;
    private final Set<String> borrowedBy;

    public LibraryItem(
            String id,
            String type,
            String title,
            String author,
            int pages,
            String summary,
            int totalCopies,
            Set<String> borrowedBy) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.author = author;
        this.pages = pages;
        this.summary = summary;
        this.totalCopies = totalCopies;
        this.borrowedBy = new HashSet<>(borrowedBy);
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

    public int getTotalCopies() {
        return totalCopies;
    }

    public Set<String> getBorrowedBy() {
        return borrowedBy;
    }

    public int getAvailableCopies() {
        return totalCopies - borrowedBy.size();
    }
}
