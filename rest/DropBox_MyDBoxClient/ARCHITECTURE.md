# How Tether works, in four pictures

Colors mean the same thing in every box diagram:
🟦 your browser · 🟩 the Tether server · 🟨 Dropbox · 🟥 secret or refused

## 1. The big picture

The web page never talks to the Dropbox API. It asks the Tether server, and the server asks Dropbox.
That makes the server a **mediator**, and it's why the Java class is called `DBoxClientMediator`.

```mermaid
flowchart LR
    page["<b>Web page</b><br/>buttons and gallery"]
    server["<b>Tether server</b><br/>Java, on your computer"]
    api["<b>Dropbox API</b>"]
    folder[("<b>Your app folder</b><br/>Apps / your app / images")]

    page -->|"① upload this picture"| server
    server -->|"② upload + access token"| api
    api -->|"③ saves the file"| folder
    api -.->|"④ saved"| server
    server -.->|"⑤ done"| page

    classDef browser fill:#dbeafe,stroke:#2563eb,color:#111827
    classDef tether fill:#dcfce7,stroke:#16a34a,color:#111827
    classDef dropbox fill:#fef9c3,stroke:#ca8a04,color:#111827
    class page browser
    class server tether
    class api,folder dropbox
```

## 2. Logging in

Tether never sees your Dropbox password. You type it on Dropbox's own page. Dropbox then gives
Tether a **token**: a temporary pass that works for about four hours. This way of logging in is
called **OAuth 2**.

```mermaid
sequenceDiagram
    actor you as You
    participant page as Web page
    participant server as Tether server
    participant dbx as Dropbox

    you->>page: press Connect
    page->>server: connect, please
    Note over server: makes a random state<br/>and remembers it
    server-->>page: address of the Dropbox login page
    page->>dbx: opens that address, with the state
    you->>dbx: type your password, press Allow
    dbx-->>page: sends you back with a code and the state
    page->>server: the code and the state

    alt the state is different
        server-->>page: login check failed, press Connect again
    else the state is the same
        server->>dbx: code, app key and app secret
        dbx-->>server: access token
        Note over server: keeps the token,<br/>the page never sees it
        server-->>page: connected, with your name
    end
```

- **Why the state?** It proves that the login coming back is the one *you* started.
- **Why a code first, and not the token?** The code travels through the browser, where it's easier
  to steal. It works only once, and it's useless without the app secret.

## 3. Where the secrets live

```mermaid
flowchart LR
    file["<b>.env file</b><br/>not on GitHub"]
    form["<b>Card 0 form</b><br/>if you type them instead"]
    memory["<b>Server memory</b><br/>app key + app secret"]
    dbx["<b>Dropbox</b>"]
    session["<b>Server session</b><br/>access token"]
    page["<b>Web page</b><br/>only a session cookie,<br/>which scripts can't read"]

    file -->|"when the app starts"| memory
    form -->|"Dropbox checks them first"| memory
    memory -->|"key + secret + login code"| dbx
    dbx -->|"access token"| session
    session -.->|"your name and minutes left,<br/>never the token"| page

    classDef browser fill:#dbeafe,stroke:#2563eb,color:#111827
    classDef dropbox fill:#fef9c3,stroke:#ca8a04,color:#111827
    classDef secret fill:#fee2e2,stroke:#dc2626,color:#111827
    class form,page browser
    class dbx dropbox
    class file,memory,session secret
```

| Secret | What it is | When it disappears |
|---|---|---|
| Dropbox password | Your own login | Tether never has it |
| App key + app secret | The app's own login | From memory, when the server stops. The `.env` file stays on your disk |
| Access token | The temporary pass to your app folder | After about four hours, or when you press Disconnect |

## 4. What an uploaded file must pass

Each check stops a different problem, so one mistake isn't enough to break everything.

```mermaid
flowchart TD
    start(["You choose a file"])
    c1{"Did the request come<br/>from the Tether page?"}
    c2{"10 MB or smaller?"}
    c3{"Is it really an image?"}
    c4["Clean the file name:<br/>../virus.exe becomes virus.png"]
    c5{"Are you connected<br/>to Dropbox?"}
    c6["Dropbox allows only<br/>the app's own folder"]
    saved(["Saved in images"])

    r1["403 refused"]
    r2["413 too large"]
    r3["415 not an image"]
    r5["401 connect again"]

    start --> c1
    c1 -->|yes| c2
    c2 -->|yes| c3
    c3 -->|yes| c4
    c4 --> c5
    c5 -->|yes| c6
    c6 --> saved
    c1 -->|no| r1
    c2 -->|no| r2
    c3 -->|no| r3
    c5 -->|no| r5

    classDef browser fill:#dbeafe,stroke:#2563eb,color:#111827
    classDef tether fill:#dcfce7,stroke:#16a34a,color:#111827
    classDef dropbox fill:#fef9c3,stroke:#ca8a04,color:#111827
    classDef refused fill:#fee2e2,stroke:#dc2626,color:#111827
    class start browser
    class c1,c2,c3,c4,c5 tether
    class c6,saved dropbox
    class r1,r2,r3,r5 refused
```

| Check | The problem it stops | Where in the code |
|---|---|---|
| From the Tether page? | Another website secretly using your connection (CSRF) | `doPost`, the `X-Tether` header |
| 10 MB or smaller? | A giant file filling the server's memory | `uploadFile` |
| Really an image? | Any other file renamed to `cat.png` | `UploadGatekeeper.detectImageType` |
| Clean the name | A name like `../` that points to another folder | `UploadGatekeeper.safeFileName` |
| Connected? | Using Dropbox without permission | `requireToken` |
| Own folder only | Reaching the rest of your Dropbox, even if Tether has a bug | Dropbox itself ("App folder" app type) |

There's one more check on the way back. File names from Dropbox are **escaped** before they're
shown, so a name containing HTML code appears as plain text and doesn't run (`escapeHtml` in
`myJS.js`).
