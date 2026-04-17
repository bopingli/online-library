# Final Project Checkout Sheet

## 1) What to say first (30-second summary)

- This project is a socket-based online library with separate server and client projects.
- The server is multithreaded and synchronizes borrow/return operations so two users cannot both take the same final copy.
- The catalog persists to a CSV file so state survives server restarts.
- The client is a JavaFX GUI with login, browse/search, borrow, return, logout, and quit.

## 2) Required feature mapping (quick references)

- Server main class: `Server` in `ServerSide/src/Server.java`
- Client main class: `Client` in `ClientSide/src/Client.java`
- Persistent catalog file: `ServerSide/data/catalog.csv`
- Borrow/return validation and synchronization: `ServerSide/src/Library.java`
- Per-client threaded socket handling: `ServerSide/src/LibraryServer.java`, `ServerSide/src/ClientHandler.java`
- Client protocol calls over sockets: `ClientSide/src/LibraryClientConnection.java`

## 3) Run commands (terminal)

Run from workspace root (folder containing `ServerSide` and `ClientSide`).

### Server

```bash
javac -d ServerSide/out ServerSide/src/*.java
java -cp ServerSide/out Server
```

### Client (Java 8 with bundled JavaFX)

```bash
javac -d ClientSide/out ClientSide/src/*.java
java -cp ClientSide/out Client
```

### Client (Java 17+ with JavaFX SDK)

```bash
javac --module-path <PATH_TO_FX_LIB> --add-modules javafx.controls -d ClientSide/out ClientSide/src/*.java
java --module-path <PATH_TO_FX_LIB> --add-modules javafx.controls -cp ClientSide/out Client
```

## 4) Demo flow for grading

1. Start server.
2. Open client A, log in as user1.
3. Open client B, log in as user2.
4. Both attempt to borrow the same single-copy item (example item with totalCopies=1).
5. Show expected result: one success, one no-copies error.
6. Show invalid return (user2 tries returning item user1 owns) and show error.
7. Show persistence:
   - user1 borrows item
   - stop server
   - restart server
   - reconnect and show item still checked out / availability updated
8. Show logout and quit buttons.

## 5) Common questions and short answers

- Why separate server/client projects?
  - Assignment requires no shared source files between server and client during development.

- How do you prevent race conditions on borrow?
  - Library methods are synchronized, and availability is checked and updated atomically in `Library`.

- How is persistence handled?
  - Server loads from and writes to `ServerSide/data/catalog.csv` on startup and state-changing operations.

- Is there an external database?
  - No, this prototype uses file persistence.

- Why no Maven?
  - Prototype is intentionally minimal; plain javac/java commands are used.

## 6) Pre-checklist before your appointment

- Server starts with no uncaught exceptions.
- Two clients can connect at the same time.
- Borrow conflict test works.
- Invalid action messages display in GUI.
- Logout and quit work cleanly.
- You can explain protocol commands: LOGIN, LIST, SEARCH, MY_ITEMS, BORROW, RETURN, LOGOUT, QUIT.
- You can point to where synchronization and persistence are implemented.
