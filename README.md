# Online Library

A client-server library system written in Java for EE 422C. A multithreaded
socket server keeps the catalog, and a JavaFX desktop client lets members log in,
search, borrow and return items, while librarians also manage the catalog, see
every loan and assign roles. Several clients can connect at once, and the server
makes sure two people can never take the last copy of the same item.

![A member's catalog and checked-out items, after trying to borrow an item with no copies left](docs/screenshots/library-borrow.webp)

## Features

- **Login.** Any username works; the first login creates a member account, and
  later logins must use the same password.
- **Two roles, checked on the server.** Every account is a **Member** or a
  **Librarian**. The server checks the role on each librarian command, so a
  modified client still can't add or remove items.
- **Catalog browsing and search.** Search matches ID, type, title, author and
  summary, case-insensitive.
- **Borrow and return.** Each item has a number of copies. Borrowing is refused
  when none are left or when you already have one.
- **My checked-out items.** A side panel shows what you have out and lets you
  return it.
- **Librarian tools.** A Librarian tab appears only for librarians. From it
  they add items, remove items that nobody has checked out, see every loan and
  who has it, and promote a member to librarian (or back).
- **Persistent data.** The catalog and checkouts are written to
  `ServerSide/data/catalog.csv` and accounts to `ServerSide/data/members.csv`,
  so everything survives a server restart.
- **Concurrent clients.** The server gives each connection its own handler
  thread, and every catalog operation is `synchronized`.

![The Librarian tab: add an item, manage the catalog, see all checked-out copies and change roles](docs/screenshots/library-librarian.webp)

| Login | Search |
| --- | --- |
| ![Login screen](docs/screenshots/library-login.webp) | ![Searching for "book"](docs/screenshots/library-search.webp) |

## How it works

```
 JavaFX client ──TCP──┐
 JavaFX client ──TCP──┼──> LibraryServer ──> ClientHandler (one thread per client)
 JavaFX client ──TCP──┘                          │
                                                 ▼
                                    Library (synchronized) <──> catalog.csv
```

| Class | Side | Role |
| --- | --- | --- |
| `Server` | server | Entry point; reads an optional port (default 5555). |
| `LibraryServer` | server | Accepts sockets and hands each one to a thread pool. |
| `ClientHandler` | server | Parses one client's commands and writes replies. |
| `Library` | server | Catalog, accounts and roles, borrow/return and librarian rules, CSV load and save. |
| `Role` | server | `MEMBER` or `LIBRARIAN`. |
| `LibraryItem` | server | One catalog entry and who has borrowed it. |
| `Client` | client | JavaFX app: login scene, Catalog tab, and Librarian tab for librarians. |
| `LibraryClientConnection` | client | Socket wrapper that speaks the protocol. |
| `ItemRow` | client | Table row model for the catalog view. |

The client runs network calls on a background executor and updates the UI with
`Platform.runLater`, so the window never freezes while waiting on the server.

### Protocol

Plain text over TCP, one command per line, fields separated by `|`.

| Command | Reply |
| --- | --- |
| `LOGIN\|user\|password` | `OK\|message\|ROLE` or `ERR\|message` |
| `LIST` | `OK\|ITEMS\|n`, then `n` lines of `ITEM\|id\|type\|title\|author\|pages\|summary\|available\|total`, then `END` |
| `SEARCH\|query` | same as `LIST` |
| `MY_ITEMS` | same as `LIST` |
| `BORROW\|id` / `RETURN\|id` | `OK\|message` or `ERR\|message` |
| `LOGOUT` / `QUIT` | `OK\|message` |

Librarian-only commands (anyone else gets `ERR|Librarians only`):

| Command | Reply |
| --- | --- |
| `ADD_ITEM\|type\|title\|author\|pages\|summary\|copies` | `OK\|Added B3: title` (ID = type's first letter + next number) |
| `REMOVE_ITEM\|id` | `OK\|message`, or `ERR` if a copy is checked out |
| `LOANS` | `OK\|LOANS\|n`, then `n` lines of `LOAN\|id\|title\|user`, then `END` |
| `SET_ROLE\|user\|MEMBER or LIBRARIAN` | `OK\|message` (a librarian can't demote themselves) |

Everything except `LOGIN`, `LOGOUT` and `QUIT` needs a logged-in session.

## Running it

Needs JDK 11 or newer. The client also needs the
[JavaFX SDK](https://openjfx.io/) (any recent version).

Start the server from the repository root:

```bash
javac -d ServerSide/out ServerSide/src/*.java
java -cp ServerSide/out Server          # or: java -cp ServerSide/out Server 6000
```

Then start one or more clients, pointing `PATH_TO_FX` at the SDK's `lib` folder:

```bash
javac --module-path PATH_TO_FX --add-modules javafx.controls -d ClientSide/out ClientSide/src/*.java
java  --module-path PATH_TO_FX --add-modules javafx.controls -cp ClientSide/out Client
```

Log in with host `localhost`, port `5555` and any username to get a member
account. Open a second client with another name to see copies disappear for
both.

On first start the server creates a librarian account, **`librarian`** with
password **`library`**, and prints it to the console. Log in with it to see the
Librarian tab, then promote your own account and change that password in
`members.csv` if the server will be shared.

## Catalog file

`ServerSide/data/catalog.csv` has one item per line:

```
id,type,title,author,pages,summary,totalCopies,borrowers
B2,Book,Design Patterns,GoF,395,Classic object oriented patterns,1,alex
```

`borrowers` is a `;`-separated list of usernames. If the file is missing or
empty, the server seeds five sample items.

`ServerSide/data/members.csv` holds `username,password,role` and is created on
first run (it's git-ignored). Passwords are stored as plain text, which is fine
for a class prototype but not for real use.
