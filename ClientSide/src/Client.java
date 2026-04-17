import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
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
                return response.message();
            }, message -> {
                loginStatusLabel.setText(message);
                stage.setScene(mainScene);
                refreshCatalog();
                refreshMyItems();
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
                    },
                    error -> mainStatusLabel.setText(error));
        });

        logoutButton.setOnAction(event -> runNetwork(connection::logout,
                response -> {
                    loggedInUser = null;
                    catalogRows.clear();
                    myRows.clear();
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

        VBox root = new VBox(10, searchBar, center, footer);
        root.setPadding(new Insets(10));

        mainScene = new Scene(root);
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
