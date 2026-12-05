# Tether: Dropbox API exercise (MyDBoxClient)

*Tether*: two ends on one wire, almost touching. You and the cloud, connected through this app.
The icon (`WebContent/images/icon.svg`) shows exactly that. The URL path stays `/MyDBoxClient/`,
because it's the redirect URI registered in the Dropbox App Console.

`sample-images/` holds flat-colour test images (penguin, cat, fish as PNG and JPG, with SVG
sources) for the upload and image-transformation features.

2023 SOA course exercise (TIES4560, task 2). It's a Java web app: an HTML/AJAX page talks to
a server-side "mediator" servlet (`DBoxClientMediator`), and the servlet calls the Dropbox HTTP
API. The point of the exercise is the **OAuth 2 flow**: the user logs in to Dropbox in the
browser, the app gets a token, and then it calls the API with that token.

Earlier attempts (a stub `TIES4560-task-2-2` and an older `MyDBoxClient` copy without "Get List")
were removed as duplicates. They are in git history (commit `54489ce`) if ever needed.

## How the credentials work

| What | Where it lives | In GitHub? |
|---|---|---|
| **User login** (your Dropbox username and password) | Typed into Dropbox's own page in the browser (Connect button). The app never sees it. | never |
| **Access token** | Returned by Dropbox after login, kept only in the page's JS memory | never |
| **App key** | Identifies the app. Environment variable `DROPBOX_APP_KEY` | no |
| **App secret** | Proves the server is the app. Environment variable `DROPBOX_APP_SECRET` | **never** |

So the login happens in the browser, and the app's own credentials stay out of the code. The 2023
version had the key and secret hardcoded, and they are still in the old GitHub repo: rotate the
secret in the Dropbox App Console, and delete or clean that repo.

## Key steps (run it)

1. **Dropbox App Console** (<https://www.dropbox.com/developers/apps>). Create or open the app:
   - Permissions tab: `account_info.read`, `files.content.write`, `file_requests.read`, then Submit.
   - Settings tab: add Redirect URI `http://localhost:8080/MyDBoxClient/`
   - Copy the App key and App secret. Generate a new secret if the old one leaked.
2. **Easiest:** copy `.env.example` to `.env` in this folder, fill in the two values, then from the
   repo root run
   `powershell -ExecutionPolicy Bypass -File rest\DropBox_MyDBoxClient\run-dropbox.ps1`.
   It loads `.env` into the app's process only (Java can't read `.env` by itself), prints only the
   variable names, and starts the app. `.env` is ignored by git. That replaces steps 2–3 below.

   **Or by hand:** set the credentials in the terminal you run from (they are never committed):
   ```
   # PowerShell
   $env:DROPBOX_APP_KEY="..."; $env:DROPBOX_APP_SECRET="..."
   # Git Bash
   export DROPBOX_APP_KEY=... DROPBOX_APP_SECRET=...
   ```
3. **Run** from the repo root (no Eclipse or Tomcat needed; you only need a JDK):
   ```
   ./mvnw -f rest/DropBox_MyDBoxClient/pom.xml jetty:run
   ```
   Or `./mvnw ... package` builds the WAR for Tomcat 9 (not 10+, the code uses `javax.servlet`).
4. **Use it:** open `http://localhost:8080/MyDBoxClient/` and press the buttons in order:

   | Button | `reqType` | What happens |
   |---|---|---|
   | Connect | `doQuery` | browser goes to Dropbox login, then comes back with `?code=` |
   | Get Token | `doQuery1` | `oauth2/token`: code is exchanged for an access token |
   | Account Info | `doQuery2` | `2/users/get_account` |
   | Upload… → Upload Image | `doQuery3` | `2/files/upload`: `images/image_initial.png` → `/MyDBoxClient_App01_files/images/` |
   | Get List | `doQuery4` | `2/file_requests/list_v2`: table of your file requests |

If a step fails, the alert shows Dropbox's error. `missing_scope` means you need to enable the
permission and press Connect again, because old tokens don't get new scopes. A
`redirect_uri` mismatch means the URI in the console isn't exactly the app URL.

## Key edits (2026-11, what was unfinished in 2023)

- **"Get List" showed nothing.** Its result area (`div10`) was hidden on load and never shown. It
  now renders a table of title, destination, file count, open/closed and link.
- **The token step always failed.** Authorize sent Dropbox an Azure `/v1/callback` URL (which didn't
  exist), and the token exchange sent `localhost`. Dropbox needs both to match exactly. Both now use
  the app root, or `DROPBOX_REDIRECT_URI` if it is set.
- **`?code=` was cut out of the URL at a fixed character offset**, which only worked on
  `localhost:8080`. It's now read by name, and removed from the address bar after use
  (it is single-use).
- **Errors are visible.** Dropbox's JSON error and status are passed to the page instead of a bare HTTP 500.
- **Credentials** come from environment variables.
- **Cleanup:** removed the dead Dropbox API v1 methods (Dropbox retired that API) and the
  commented-out debug code. Repeated request code is merged into `postJson` and `readResponse`.

**Verified against live Dropbox on 2026-12-05:** Connect, Get Token, Account Info, Upload Image
and Get List all work.

What the errors mean (learned while testing):
- **400** "not permitted… required scope": the app doesn't have that permission. Tick it on the
  Permissions tab and press Submit.
- **401** `missing_scope`: the app has the permission, but the token is older than the change.
  Press Connect again.
- **400 when clicking quickly:** a step ran before the previous one finished, for example the
  single-use code was sent twice, or Account Info ran before the token arrived.

## Nice to do

- **PKCE login: no app secret at all.** Dropbox supports OAuth with PKCE (`code_challenge` /
  `code_verifier`). The secret is no longer needed and only the public app key remains. This is the
  modern way for browser apps and removes the "credentials in GitHub" problem completely.
- **List files, not file requests.** "Get List" shows file *requests* (upload links you made for
  other people), so a normal account usually shows none. `2/files/list_folder` with
  `{"path": "/MyDBoxClient_App01_files/images"}` would show the uploaded image, which is more
  useful.
- **Keep the token server-side** in the `HttpSession` instead of sending it back and forth through JS.
- **Upload any file:** add a file `<input>` instead of the fixed `image_initial.png`.
- **Disable each button while its request is running**, so a quick double click can't send the
  single-use code twice.
- **Loading animation from the icon:** a line appears between the U's, the spark turns into a ball
  that bounces between their straight parts, then returns.
- **Deploy to Azure:** the 2023 attempt used a GitHub Actions workflow (in history,
  `2_DropBoxAPI_vaww2/.github/workflows/`). It failed partly because the pom was in a subfolder
  and the workflow built the repo root. Put the app settings `DROPBOX_*` and `DROPBOX_REDIRECT_URI`
  (`https://<site>.azurewebsites.net/`) in Azure, and add that URI in the Dropbox console.
- **Jakarta / Tomcat 10:** rename `javax.servlet` to `jakarta.servlet` and update the dependency.
