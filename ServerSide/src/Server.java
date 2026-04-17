public class Server {
    public static void main(String[] args) {
        int port = 5555;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                System.out.println("Invalid port in args, using default 5555");
            }
        }

        LibraryServer libraryServer = new LibraryServer(port, "ServerSide/data/catalog.csv");
        libraryServer.start();
    }
}
