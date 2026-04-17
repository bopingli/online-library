import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class ItemRow {
    private final StringProperty id;
    private final StringProperty type;
    private final StringProperty title;
    private final StringProperty author;
    private final IntegerProperty pages;
    private final StringProperty summary;
    private final IntegerProperty availableCopies;
    private final IntegerProperty totalCopies;

    public ItemRow(String id, String type, String title, String author, int pages, String summary, int availableCopies, int totalCopies) {
        this.id = new SimpleStringProperty(id);
        this.type = new SimpleStringProperty(type);
        this.title = new SimpleStringProperty(title);
        this.author = new SimpleStringProperty(author);
        this.pages = new SimpleIntegerProperty(pages);
        this.summary = new SimpleStringProperty(summary);
        this.availableCopies = new SimpleIntegerProperty(availableCopies);
        this.totalCopies = new SimpleIntegerProperty(totalCopies);
    }

    public String getId() {
        return id.get();
    }

    public StringProperty idProperty() {
        return id;
    }

    public StringProperty typeProperty() {
        return type;
    }

    public StringProperty titleProperty() {
        return title;
    }

    public StringProperty authorProperty() {
        return author;
    }

    public IntegerProperty availableCopiesProperty() {
        return availableCopies;
    }

    @Override
    public String toString() {
        return getId() + " - " + title.get() + " (" + availableCopies.get() + "/" + totalCopies.get() + " available)";
    }
}
