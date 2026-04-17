import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LibraryServer {
    private final int port;
    private final Library library;
    private final ExecutorService pool;

    public LibraryServer(int port, String catalogPath) {
        this.port = port;
        this.library = new Library(catalogPath);
        this.pool = Executors.newCachedThreadPool();
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Library server started on port " + port);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                pool.submit(new ClientHandler(clientSocket, library));
            }
        } catch (IOException e) {
            System.out.println("Server stopped: " + e.getMessage());
        } finally {
            pool.shutdownNow();
        }
    }
}
