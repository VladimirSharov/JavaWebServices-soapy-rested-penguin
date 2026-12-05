# Tether: Dropbox API exercise (MyDBoxClient)

*Tether*: two ends on one wire, almost touching. You and the cloud, connected through this app.
The icon (`WebContent/images/icon.svg`) shows exactly that. The URL path stays `/MyDBoxClient/`,
because it's the redirect URI registered in the Dropbox App Console.

2023 SOA course exercise (TIES4560, task 2). It's a Java web app: a page talks to a server-side
"mediator" servlet (`DBoxClientMediator`), and the servlet calls the Dropbox HTTP API. The core of
the exercise is the **OAuth 2 flow**: the user logs in to Dropbox in the browser, the app gets a
token, and then it calls the API with that token.

Earlier attempts (a stub `TIES4560-task-2-2` and an older `MyDBoxClient` copy) were removed as
duplicates. They are in git history (commit `54489ce`).

## What it does

| Card | `reqType` | Dropbox call |
|---|---|---|
| 0 App credentials | `credStatus`, `credSet` (form, from this computer only) | `check/app`: validates key + secret without any user login |
| 1 Connect | `connect`, then `token` automatically on return | `oauth2/authorize` (with a `state` check), `oauth2/token` |
| (status line) | `status` | none: the server knows the token's expiry |
| 1 Disconnect | `disconnect` | `auth/token/revoke`, and the session is cleared |
| 2 Account | `account` | `users/get_account` |
| 3 Upload samples | `uploadSamples` | `files/upload` of the bundled animals into `images/` |
| 3 Upload my file | `uploadFile` | `files/upload`, after the gatekeeper checks |
| 4 Get list | `list`, then `thumb` per file | `files/list_folder`, `files/get_thumbnail_v2` |

Files go to the app's own folder in Dropbox: **dropbox.com → All files → Apps → (your app) → images**.

**Design decision: "App folder" app type.** Chosen when the app was created (it can't be changed
later). Dropbox treats `Apps/<app>/` as the app's whole Dropbox: "/" in the API means that folder,
and nothing outside it is reachable, whatever the code does. The permissions (scopes) decide *what*
the app may do; the app type decides *where*.

**Request protection.** Every action is a POST carrying the header `X-Tether: 1`, which only this
page sends. Other websites can make the browser open links or submit forms to `localhost`, and
Firefox even sends the session cookie along, but they can't add a custom header. Only thumbnails
(`<img>`) use GET.

## How the credentials work

| What | Where it lives | In GitHub? |
|---|---|---|
| **User login** (Dropbox username and password) | typed into Dropbox's own page; the app never sees it | never |
| **Access token** | the server-side session (the page never sees it); expires after ~4 hours | never |
| **App key** | `DROPBOX_APP_KEY` from `.env`, or entered in card 0 (memory only); shown in plain text | no |
| **App secret** | `DROPBOX_APP_SECRET` from `.env`, or entered in card 0 (memory only); masked, never sent back to the page | **never** |

Card 0 shows whether the key and secret are set, where they came from (`.env` or the page), and
whether Dropbox accepts them. Values entered on the page are checked with Dropbox first: wrong ones
are rejected and change nothing. They're accepted only from this computer, and gone when the server
stops.

The 2023 version had the key and secret hardcoded, and they are still in the old GitHub repo:
rotate the secret in the Dropbox App Console, and delete or clean that repo.

## Key steps (run it)

1. **Dropbox App Console** (<https://www.dropbox.com/developers/apps>), your app:
   - Permissions tab: `account_info.read`, `files.metadata.read`, `files.content.read`,
     `files.content.write`, then **Submit**. (`file_requests.read` is no longer needed.)
   - Settings tab: add the Redirect URI `http://localhost:8080/MyDBoxClient/` and press **Add**.
2. Copy `.env.example` to `.env` in this folder and fill in the app key and secret. `.env` is
   ignored by git.
3. From the repo root:
   ```
   powershell -ExecutionPolicy Bypass -File rest\DropBox_MyDBoxClient\run-dropbox.ps1
   ```
   It loads `.env` into the app's process only (Java can't read `.env` by itself), prints only
   the variable names, and starts the app. When it's ready it prints the address to open. Stop
   with Ctrl+C.

   Or by hand: set `$env:DROPBOX_APP_KEY` / `$env:DROPBOX_APP_SECRET` in your terminal, then
   `./mvnw -f rest/DropBox_MyDBoxClient/pom.xml jetty:run`. `./mvnw ... package` builds a WAR for
   Tomcat 9 (not 10+, the code uses `javax.servlet`).
4. Open `http://localhost:8080/MyDBoxClient/`, press **Connect**, allow the app in Dropbox, and
   you're back and connected. Then upload the samples and press **Get list**.

### Upload rules (the gatekeeper, `UploadGatekeeper.java`)

- At most **10 MB**.
- The **content** must be PNG, JPEG, GIF or WebP, checked by the file's first bytes ("magic
  number"), not by its name. A text file called `cat.png` is rejected.
- The name is cleaned: no folders (`../`), only letters, digits, `.`, `-`, `_`, and the extension
  of the real type. A PNG named `virus.exe` is saved as `virus.png`.

Bundled samples (`WebContent/samples/`, SVG sources in `sample-images/`) can only be uploaded by
name from a fixed list. The browser never names a server file.

## What the errors mean

- **400** "not permitted… required scope": the app doesn't have that permission. Tick it on the
  Permissions tab and press Submit.
- **401** `missing_scope`, `expired_access_token` or `invalid_access_token`: the token is too old for
  the current permissions, has expired, or was revoked. The status line turns red. Press Connect.
- **redirect_uri mismatch:** the URI in the console isn't exactly `http://localhost:8080/MyDBoxClient/`
  (check the trailing `/` and that you pressed Add).
- **Login check failed (state mismatch):** the login was started in another tab or session, or the
  page was reloaded during login. Press Connect again.

## History

**2026-11: what was unfinished in 2023**
- "Get List" never showed anything (its result area stayed hidden).
- The token step always failed: authorize and token exchange used different redirect URIs.
- The `?code=` was cut out of the URL at a fixed character offset (only worked on `localhost:8080`).
- Errors were invisible (bare HTTP 500); credentials were hardcoded; dead Dropbox API v1 code.

**2026-12-05:** verified against live Dropbox. Security fixes: the upload used to read any
server file the browser named (e.g. `WEB-INF/web.xml`), and Dropbox data was inserted into the
page as raw HTML (XSS). Renamed to Tether.

**2026-12-05 (later):** reworked into cards. The token moved to the server session (it survives
reloads, and the page never sees it). Login finishes automatically with a `state` check, there's a
status line with expiry and a Disconnect button that revokes the token, upload from the computer
goes through the gatekeeper, sample animals can be chosen, and Get list became a thumbnail
gallery of the `images/` folder instead of file requests. Every button is locked while its request
runs. Then: card 0 (app credentials check/enter), no-cache headers (a stale cached script had broken
the Connect button), and CSRF protection (POST + `X-Tether` header).

## Next (planned 2026-12-05, in this order)

1. **Architecture page with diagrams** (`ARCHITECTURE.md`, Mermaid diagrams that GitHub and VS Code
   draw automatically):
   - the big picture: browser ↔ Tether servlet ↔ Dropbox
   - the login flow: Connect → Dropbox login → code + state → token → session
   - where secrets live: `.env` → server memory → session, and what the page never sees
   - the security layers: gatekeeper, `X-Tether` header, app-folder limit, state check, escaping

   Later: tutorial screenshots in this README, and the loading animation from the icon.
2. **Image lab:** a servlet that downloads an image from Dropbox (`files/download`), changes its
   pixels with Java's built-in `ImageIO` / `BufferedImage`, and shows the result or uploads it back.
   Transforms, each offered on the gallery thumbnails:
   - invert colours (warm-up)
   - the **ECB penguin**: AES-ECB vs CBC on the raw pixels, not on the PNG file
   - a pixel shuffle with a key (reversible; a colour histogram shows it isn't encryption)

   **Exercise:** a duplicate check with Dropbox's `content_hash`. Split the file into 4 MB blocks,
   SHA-256 each block, then SHA-256 the joined block hashes. Compare with the `content_hash` in the
   folder list and skip the upload if they're equal. (Same name + same content is already no
   duplicate in Dropbox; same content under a different name needs the hash.)
3. **Red section: "bad practice" demo mode** (details under Nice to do below).

## Nice to do

- **"Bad practice" demo mode** (the user's idea, off by default): a switch that disables one check,
  so the consequences become visible in a red card. For example, without the name check, a thumbnail
  request for `../projects/pomo/dont-read-me.txt` reads a file outside `images/`. The test file
  must be inside the app folder (`Apps/<app>/projects/pomo/`): the app type keeps everything else
  out of reach even then, which is the second lesson. Known training apps doing this on purpose:
  OWASP WebGoat (Java), Juice Shop, DVWA.
- **Batch upload for many files:** `upload_session/start` + `upload_session/finish_batch_v2` commits
  all files in one operation instead of one request per file. That avoids 429 (rate limit) and
  `too_many_write_operations`.
- **Image lab:** a servlet that downloads an image from Dropbox, transforms it, and shows/uploads the
  result. Invert colours, the ECB penguin (AES-ECB vs CBC on raw pixels), pixel shuffle with a key.
- **Loading animation from the icon:** a line appears between the U's, the spark turns into a ball
  that bounces between their straight parts, then returns.
- **PKCE login: no app secret at all.** With `code_challenge` / `code_verifier` only the public app
  key is needed.
- **Delete a file** from the gallery (`files/delete_v2`) and **open the full image**
  (`files/get_temporary_link`).
- **Tutorial screenshots** in this README.
- **Deploy to Azure:** set `DROPBOX_*` and `DROPBOX_REDIRECT_URI` (`https://<site>.azurewebsites.net/`)
  in Azure and add that URI in the Dropbox console. Mark the session cookie `Secure` there.
- **Jakarta / Tomcat 10:** rename `javax.servlet` to `jakarta.servlet` and update the dependency.
