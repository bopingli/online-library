import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class BorrowPageMock extends Application {
    private final ObservableList<MockItem> catalogRows = FXCollections.observableArrayList();
    private final ObservableList<MockItem> myRows = FXCollections.observableArrayList();

    private TableView<MockItem> catalogTable;
    private ListView<MockItem> myItemsList;
    private Label statusLabel;
    private TextField searchField;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Borrow Page Mock (No Server)");
        seedData();

        searchField = new TextField();
        searchField.setPromptText("Search title/author/type...");

        Button searchButton = new Button("Search");
        Button clearButton = new Button("Clear");
        Button borrowButton = new Button("Borrow Selected");
        Button returnButton = new Button("Return Selected");
        Button refreshButton = new Button("Reset Mock Data");

        catalogTable = buildCatalogTable();
        myItemsList = new ListView<>(myRows);
        myItemsList.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

        searchButton.setOnAction(event -> applySearch());
        clearButton.setOnAction(event -> {
            searchField.clear();
            resetCatalogView();
            setStatus("Search cleared");
        });

        borrowButton.setOnAction(event -> {
            MockItem selected = catalogTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                setStatus("Select an item to borrow");
                return;
            }
            if (selected.availableCopies <= 0) {
                setStatus("No copies available");
                return;
            }

            selected.availableCopies -= 1;
            myRows.add(new MockItem(selected.id, selected.type, selected.title, selected.author, 1, selected.totalCopies));
            catalogTable.refresh();
            setStatus("Borrowed: " + selected.title);
        });

        returnButton.setOnAction(event -> {
            MockItem selected = myItemsList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                setStatus("Select one of your checked-out items");
                return;
            }

            myRows.remove(selected);
            for (MockItem item : catalogRows) {
                if (item.id.equals(selected.id)) {
                    item.availableCopies += 1;
                    break;
                }
            }
            catalogTable.refresh();
            setStatus("Returned: " + selected.title);
        });

        refreshButton.setOnAction(event -> {
            seedData();
            setStatus("Mock data reset");
        });

        HBox searchBar = new HBox(8, searchField, searchButton, clearButton, refreshButton);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        VBox left = new VBox(8, new Label("Catalog"), catalogTable, borrowButton);
        VBox right = new VBox(8, new Label("My Checked-Out Items"), myItemsList, returnButton);
        VBox.setVgrow(catalogTable, Priority.ALWAYS);
        VBox.setVgrow(myItemsList, Priority.ALWAYS);
        HBox center = new HBox(10, left, right);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);

        statusLabel = new Label("Ready (mock UI only, no networking)");

        VBox root = new VBox(10, searchBar, center, statusLabel);
        root.setPadding(new Insets(12));
        VBox.setVgrow(center, Priority.ALWAYS);

        stage.setScene(new Scene(root, 920, 600));
        stage.show();
    }

    private TableView<MockItem> buildCatalogTable() {
        TableView<MockItem> table = new TableView<>(catalogRows);

        TableColumn<MockItem, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));

        TableColumn<MockItem, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(new PropertyValueFactory<>("title"));

        TableColumn<MockItem, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(new PropertyValueFactory<>("type"));

        TableColumn<MockItem, String> authorCol = new TableColumn<>("Author");
        authorCol.setCellValueFactory(new PropertyValueFactory<>("author"));

        TableColumn<MockItem, Integer> availableCol = new TableColumn<>("Available");
        availableCol.setCellValueFactory(new PropertyValueFactory<>("availableCopies"));

        table.getColumns().add(idCol);
        table.getColumns().add(titleCol);
        table.getColumns().add(typeCol);
        table.getColumns().add(authorCol);
        table.getColumns().add(availableCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private void seedData() {
        catalogRows.clear();
        myRows.clear();
        catalogRows.add(new MockItem("B2", "Book", "Design Patterns", "GoF", 1, 1));
        catalogRows.add(new MockItem("B1", "Book", "Clean Code", "Robert Martin", 2, 2));
        catalogRows.add(new MockItem("D1", "DVD", "Inception", "Christopher Nolan", 2, 2));
        catalogRows.add(new MockItem("A1", "Audiobook", "The Hobbit", "JRR Tolkien", 1, 1));
        catalogRows.add(new MockItem("G1", "Game", "Chess Set", "Classic", 3, 3));
    }

    private void applySearch() {
        String query = searchField.getText();
        if (query == null || query.trim().isEmpty()) {
            resetCatalogView();
            setStatus("Showing all items");
            return;
        }

        String q = query.toLowerCase().trim();
        ObservableList<MockItem> filtered = FXCollections.observableArrayList();
        for (MockItem item : catalogRows) {
            if (item.id.toLowerCase().contains(q)
                    || item.title.toLowerCase().contains(q)
                    || item.author.toLowerCase().contains(q)
                    || item.type.toLowerCase().contains(q)) {
                filtered.add(item);
            }
        }
        catalogTable.setItems(filtered);
        setStatus("Filtered to " + filtered.size() + " item(s)");
    }

    private void resetCatalogView() {
        catalogTable.setItems(catalogRows);
        catalogTable.refresh();
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    public static void main(String[] args) {
        launch(args);
    }

    public static class MockItem {
        private final String id;
        private final String type;
        private final String title;
        private final String author;
        private int availableCopies;
        private final int totalCopies;

        public MockItem(String id, String type, String title, String author, int availableCopies, int totalCopies) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.author = author;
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

        public int getAvailableCopies() {
            return availableCopies;
        }

        @Override
        public String toString() {
            return id + " - " + title;
        }
    }
}
