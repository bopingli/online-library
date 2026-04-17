# Frontend Borrow Page Mock (No Server)

This folder is a standalone mock GUI that only demonstrates the borrow/return page frontend.

- No sockets
- No server required
- No persistence

It is useful for showing UI layout and interactions during a progress check.

## Run (Java 8 with bundled JavaFX)

From workspace root:

```bash
javac -d FrontendBorrowMock/out FrontendBorrowMock/src/*.java
java -cp FrontendBorrowMock/out BorrowPageMock
```

## Run (Java 17+ with JavaFX SDK)

```bash
javac --module-path <PATH_TO_FX_LIB> --add-modules javafx.controls -d FrontendBorrowMock/out FrontendBorrowMock/src/*.java
java --module-path <PATH_TO_FX_LIB> --add-modules javafx.controls -cp FrontendBorrowMock/out BorrowPageMock
```

## What it shows

- Catalog table
- Search box
- Borrow selected button
- My checked-out list
- Return selected button
- Status messages

## Notes

- This is intentionally UI-only and does not replace the real client.
- It keeps mock data in memory while the app is open.
