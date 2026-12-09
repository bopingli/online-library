import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.layout.GridPane;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Client extends Application {
    private final LibraryClientConnection connection = new LibraryClientConnection();
    private final ExecutorService networkExecutor = Executors.newSingleThreadExecutor();

    private Stage stage;
    private String loggedInUser;

    private final ObservableList<ItemRow> catalogRows = FXCollections.observableArrayList();
    private final ObservableList<ItemRow> myRows = FXCollections.observableArrayList();
    private final ObservableList<String[]> loanRows = FXCollections.observableArrayList();

    private boolean librarian;
    private TabPane tabs;
    private Tab librarianTab;
    private Label whoLabel;

    private Scene loginScene;
    private Scene mainScene;

    private Label loginStatusLabel;
    private Label mainStatusLabel;
    private TableView<ItemRow> catalogTable;
    private ListView<ItemRow> myItemsList;

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        buildLoginScene();
        buildMainScene();

        stage.setTitle("Library Client");
        stage.setScene(loginScene);
        stage.setWidth(900);
        stage.setHeight(600);
        stage.show();
    }

    @Override
    public void stop() {
        connection.quit();
        networkExecutor.shutdownNow();
    }

    private void buildLoginScene() {
        TextField hostField = new TextField("localhost");
        TextField portField = new TextField("5555");
        TextField usernameField = new TextField();
        PasswordField passwordField = new PasswordField();
        Button loginButton = new Button("Login");
        loginStatusLabel = new Label();

        hostField.setPromptText("Host");
        portField.setPromptText("Port");
        usernameField.setPromptText("Username");
        passwordField.setPromptText("Password (optional)");

        loginButton.setOnAction(event -> {
            String host = hostField.getText().trim();
            int port;
            try {
                port = Integer.parseInt(portField.getText().trim());
            } catch (NumberFormatException e) {
                loginStatusLabel.setText("Port must be a number");
                return;
            }

            String username = usernameField.getText().trim();
            String password = passwordField.getText();
            if (username.isEmpty()) {
                loginStatusLabel.setText("Username is required");
                return;
            }

            loginStatusLabel.setText("Connecting...");
            runNetwork(() -> {
                connection.connect(host, port);
                LibraryClientConnection.Response response = connection.login(username, password);
                if (!response.ok()) {
                    throw new IOException(response.message());
                }
                loggedInUser = username;
                librarian = "LIBRARIAN".equals(response.role());
                return response.message();
            }, message -> {
                loginStatusLabel.setText(message);
                whoLabel.setText("Signed in as " + loggedInUser + " · " + (librarian ? "Librarian" : "Member"));
                if (librarian && !tabs.getTabs().contains(librarianTab)) {
                    tabs.getTabs().add(librarianTab);
                } else if (!librarian) {
                    tabs.getTabs().remove(librarianTab);
                }
                tabs.getSelectionModel().selectFirst();
                mainStatusLabel.setText(message);
                stage.setScene(mainScene);
                refreshCatalog();
                refreshMyItems();
                if (librarian) {
                    refreshLoans();
                }
            }, error -> loginStatusLabel.setText(error));
        });

        VBox form = new VBox(10,
                new Label("Host"), hostField,
                new Label("Port"), portField,
                new Label("Username"), usernameField,
                new Label("Password"), passwordField,
                loginButton,
                loginStatusLabel);
        form.setPadding(new Insets(20));
        form.setAlignment(Pos.CENTER_LEFT);

        BorderPane root = new BorderPane();
        root.setCenter(form);
        root.setPadding(new Insets(20));
        loginScene = new Scene(root);
    }

    private void buildMainScene() {
        TextField searchField = new TextField();
        searchField.setPromptText("Search catalog...");

        Button searchButton = new Button("Search");
        Button clearSearchButton = new Button("Clear");
        Button refreshButton = new Button("Refresh");
        Button borrowButton = new Button("Borrow Selected");
        Button returnButton = new Button("Return Selected");
        Button logoutButton = new Button("Logout");
        Button quitButton = new Button("Quit");

        catalogTable = new TableView<>(catalogRows);
        TableColumn<ItemRow, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));
        TableColumn<ItemRow, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(new PropertyValueFactory<>("title"));
        TableColumn<ItemRow, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(new PropertyValueFactory<>("type"));
        TableColumn<ItemRow, String> authorCol = new TableColumn<>("Author");
        authorCol.setCellValueFactory(new PropertyValueFactory<>("author"));
        TableColumn<ItemRow, Number> availCol = new TableColumn<>("Available");
        availCol.setCellValueFactory(new PropertyValueFactory<>("availableCopies"));

        catalogTable.getColumns().addAll(idCol, titleCol, typeCol, authorCol, availCol);
        catalogTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        myItemsList = new ListView<>(myRows);

        searchButton.setOnAction(event -> {
            String query = searchField.getText().trim();
            runNetwork(() -> query.isEmpty() ? connection.listItems() : connection.searchItems(query),
                    rows -> {
                        catalogRows.setAll(rows);
                        mainStatusLabel.setText("Catalog updated");
                    },
                    error -> mainStatusLabel.setText(error));
        });

        clearSearchButton.setOnAction(event -> {
            searchField.clear();
            refreshCatalog();
        });

        refreshButton.setOnAction(event -> {
            refreshCatalog();
            refreshMyItems();
        });

        borrowButton.setOnAction(event -> {
            ItemRow selected = catalogTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                mainStatusLabel.setText("Select an item to borrow");
                return;
            }
            runNetwork(() -> connection.borrow(selected.getId()),
                    response -> {
                        mainStatusLabel.setText(response.message());
                        refreshCatalog();
                        refreshMyItems();
                        if (librarian) {
                            refreshLoans();
                        }
                    },
                    error -> mainStatusLabel.setText(error));
        });

        returnButton.setOnAction(event -> {
            ItemRow selected = myItemsList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                mainStatusLabel.setText("Select one of your items to return");
                return;
            }
            runNetwork(() -> connection.returnItem(selected.getId()),
                    response -> {
                        mainStatusLabel.setText(response.message());
                        refreshCatalog();
                        refreshMyItems();
                        if (librarian) {
                            refreshLoans();
                        }
                    },
                    error -> mainStatusLabel.setText(error));
        });

        logoutButton.setOnAction(event -> runNetwork(connection::logout,
                response -> {
                    loggedInUser = null;
                    librarian = false;
                    catalogRows.clear();
                    myRows.clear();
                    loanRows.clear();
                    mainStatusLabel.setText("Logged out");
                    stage.setScene(loginScene);
                },
                error -> mainStatusLabel.setText(error)));

        quitButton.setOnAction(event -> Platform.exit());

        HBox searchBar = new HBox(8, searchField, searchButton, clearSearchButton, refreshButton);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        VBox leftPane = new VBox(8, new Label("Catalog"), catalogTable, borrowButton);
        VBox.setVgrow(catalogTable, Priority.ALWAYS);
        VBox rightPane = new VBox(8, new Label("My Checked-Out Items"), myItemsList, returnButton);
        VBox.setVgrow(myItemsList, Priority.ALWAYS);

        HBox center = new HBox(10, leftPane, rightPane);
        HBox.setHgrow(leftPane, Priority.ALWAYS);
        HBox.setHgrow(rightPane, Priority.ALWAYS);

        mainStatusLabel = new Label("Logged in");
        HBox footer = new HBox(10, mainStatusLabel, logoutButton, quitButton);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox catalogPane = new VBox(10, searchBar, center);
        catalogPane.setPadding(new Insets(10, 0, 0, 0));
        VBox.setVgrow(center, Priority.ALWAYS);
        Tab catalogTab = new Tab("Catalog", catalogPane);
        catalogTab.setClosable(false);
        librarianTab = new Tab("Librarian", buildLibrarianPane());
        librarianTab.setClosable(false);
        tabs = new TabPane(catalogTab);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        whoLabel = new Label();
        whoLabel.setStyle("-fx-font-weight: bold");

        VBox root = new VBox(10, whoLabel, tabs, footer);
        root.setPadding(new Insets(10));

        mainScene = new Scene(root);
    }

    /** Tools only librarians see: add and remove items, see every loan, change roles. */
    private VBox buildLibrarianPane() {
        ComboBox<String> typeBox = new ComboBox<>(FXCollections.observableArrayList(
                "Book", "DVD", "Audiobook", "Game", "Magazine"));
        typeBox.setEditable(true);
        typeBox.setValue("Book");
        TextField titleField = new TextField();
        TextField authorField = new TextField();
        TextField pagesField = new TextField("0");
        TextField summaryField = new TextField();
        TextField copiesField = new TextField("1");
        Button addButton = new Button("Add to catalog");

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        String[] labels = {"Type", "Title", "Author", "Pages", "Summary", "Copies"};
        javafx.scene.Node[] inputs = {typeBox, titleField, authorField, pagesField, summaryField, copiesField};
        for (int i = 0; i < labels.length; i++) {
            form.addRow(i, new Label(labels[i]), inputs[i]);
        }
        form.add(addButton, 1, labels.length);

        addButton.setOnAction(event -> {
            int pages;
            int copies;
            try {
                pages = Integer.parseInt(pagesField.getText().trim());
                copies = Integer.parseInt(copiesField.getText().trim());
            } catch (NumberFormatException e) {
                mainStatusLabel.setText("Pages and copies must be numbers");
                return;
            }
            String type = typeBox.getEditor().getText().trim();
            runNetwork(() -> connection.addItem(type, titleField.getText(), authorField.getText(),
                            pages, summaryField.getText(), copies),
                    response -> {
                        mainStatusLabel.setText(response.message());
                        if (response.ok()) {
                            titleField.clear();
                            authorField.clear();
                            summaryField.clear();
                            pagesField.setText("0");
                            copiesField.setText("1");
                        }
                        refreshCatalog();
                    },
                    error -> mainStatusLabel.setText(error));
        });

        ListView<ItemRow> manageList = new ListView<>(catalogRows);
        Button removeButton = new Button("Remove Selected");
        removeButton.setOnAction(event -> {
            ItemRow selected = manageList.getSelectionModel().getSelectedItem();
            if (selected == null) {
                mainStatusLabel.setText("Select an item to remove");
                return;
            }
            runNetwork(() -> connection.removeItem(selected.getId()),
                    response -> {
                        mainStatusLabel.setText(response.message());
                        refreshCatalog();
                    },
                    error -> mainStatusLabel.setText(error));
        });

        TableView<String[]> loansTable = new TableView<>(loanRows);
        String[] loanHeaders = {"ID", "Title", "Borrowed by"};
        for (int i = 0; i < loanHeaders.length; i++) {
            final int col = i;
            TableColumn<String[], String> column = new TableColumn<>(loanHeaders[i]);
            column.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue()[col]));
            loansTable.getColumns().add(column);
        }
        loansTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        loansTable.setPlaceholder(new Label("Nothing is checked out"));
        Button refreshLoansButton = new Button("Refresh Loans");
        refreshLoansButton.setOnAction(event -> refreshLoans());

        TextField roleUserField = new TextField();
        roleUserField.setPromptText("Username");
        ComboBox<String> roleBox = new ComboBox<>(FXCollections.observableArrayList("MEMBER", "LIBRARIAN"));
        roleBox.setValue("LIBRARIAN");
        Button setRoleButton = new Button("Set Role");
        setRoleButton.setOnAction(event -> {
            String user = roleUserField.getText().trim();
            if (user.isEmpty()) {
                mainStatusLabel.setText("Enter a username");
                return;
            }
            runNetwork(() -> connection.setRole(user, roleBox.getValue()),
                    response -> mainStatusLabel.setText(response.message()),
                    error -> mainStatusLabel.setText(error));
        });

        VBox addPane = new VBox(8, new Label("Add an item"), form);
        VBox removePane = new VBox(8, new Label("Manage catalog"), manageList, removeButton);
        VBox.setVgrow(manageList, Priority.ALWAYS);
        VBox loansPane = new VBox(8, new Label("All checked-out copies"), loansTable, refreshLoansButton);
        VBox.setVgrow(loansTable, Priority.ALWAYS);
        HBox panes = new HBox(14, addPane, removePane, loansPane);
        HBox.setHgrow(removePane, Priority.ALWAYS);
        HBox.setHgrow(loansPane, Priority.ALWAYS);
        VBox.setVgrow(panes, Priority.ALWAYS);

        HBox rolesRow = new HBox(8, new Label("Change a member's role"), roleUserField, roleBox, setRoleButton);
        rolesRow.setAlignment(Pos.CENTER_LEFT);

        VBox pane = new VBox(12, panes, rolesRow);
        pane.setPadding(new Insets(10, 0, 0, 0));
        return pane;
    }

    private void refreshLoans() {
        runNetwork(connection::loans,
                rows -> loanRows.setAll(rows),
                error -> mainStatusLabel.setText(error));
    }

    private void refreshCatalog() {
        runNetwork(connection::listItems,
                rows -> catalogRows.setAll(rows),
                error -> mainStatusLabel.setText(error));
    }

    private void refreshMyItems() {
        runNetwork(connection::myItems,
                rows -> myRows.setAll(rows),
                error -> mainStatusLabel.setText(error));
    }

    private <T> void runNetwork(NetworkCall<T> call, SuccessHandler<T> onSuccess, ErrorHandler onError) {
        networkExecutor.submit(() -> {
            try {
                T result = call.execute();
                Platform.runLater(() -> onSuccess.handle(result));
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Network error" : e.getMessage();
                Platform.runLater(() -> onError.handle(message));
            }
        });
    }

    public static void main(String[] args) {
        launch(args);
    }

    @FunctionalInterface
    private interface NetworkCall<T> {
        T execute() throws Exception;
    }

    @FunctionalInterface
    private interface SuccessHandler<T> {
        void handle(T result);
    }

    @FunctionalInterface
    private interface ErrorHandler {
        void handle(String errorMessage);
    }
}
