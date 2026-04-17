# Online Library Prototype (Bare Minimum)

This workspace contains two separate projects (no shared source files):

- `ServerSide` (top class: `Server`)
- `ClientSide` (top class: `Client`)

## Features implemented

- Socket-based server/client communication
- Multithreaded server (one handler per client)
- Synchronized borrow/return logic to prevent over-borrowing
- Persistent catalog storage in `ServerSide/data/catalog.csv`
- JavaFX client GUI with:
  - Login (username + optional password)
  - Catalog browsing and search
  - Borrow selected item
  - View checked-out items
  - Return selected item
  - Logout and Quit

## Run (server)

From workspace root:

```bash
javac -d ServerSide/out ServerSide/src/*.java
java -cp ServerSide/out Server
```

Optional custom port:

```bash
java -cp ServerSide/out Server 5555
```

## Run (client)

You need JavaFX SDK installed and on module path. Example command:

```bash
javac --module-path <PATH_TO_FX_LIB> --add-modules javafx.controls -d ClientSide/out ClientSide/src/*.java
java --module-path <PATH_TO_FX_LIB> --add-modules javafx.controls -cp ClientSide/out Client
```

Login defaults:

- Host: `localhost`
- Port: `5555`
- Any username works; first login creates that member.
- Password is optional; if you set one, future logins for that username must match it.
