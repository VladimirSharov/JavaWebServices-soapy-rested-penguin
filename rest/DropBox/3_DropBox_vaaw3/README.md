# MyDBoxClient (Dropbox mediator, final version)

A Java web app (servlet + AJAX page) that talks to the Dropbox HTTP API through a server-side
"mediator" servlet, `DBoxClientMediator`. The page buttons go through the steps in order:

| Button | `reqType` | Dropbox call |
|---|---|---|
| Connect | `doQuery` | builds the `oauth2/authorize` URL; the browser is sent to Dropbox |
| Get Token | `doQuery1` | `oauth2/token`: exchanges the returned `?code=` for an access token |
| Account Info | `doQuery2` | `2/users/get_account` |
| Upload… / Upload Image | `doQuery3` | `2/files/upload`: uploads `images/image_initial.png` to `/MyDBoxClient_App01_files/images/` |
| Get List | `doQuery4` | `2/file_requests/list_v2`: lists the account's file requests |

## What was unfinished (completed 2026-11)

The 2023 version stopped partway through adding "Get List" and moving from localhost to Azure:

1. **"Get List" never showed anything.** `customize()` hides `div10`, and `doQuery4_back` wrote
   into it without showing it again. It now shows the div and renders the file requests as a table
   (title, destination, file count, open/closed, link), or a "none found" message.
2. **The token step could not succeed.** Authorize used
   `https://websitetest591203.azurewebsites.net/v1/callback`, but the token exchange used
   `http://localhost:8080/MyDBoxClient/`. Dropbox rejects the exchange unless both match exactly.
   `/v1/callback` didn't exist in the app either. Both steps now use one redirect URI: the app
   root, derived from the request, or `DROPBOX_REDIRECT_URI` if that is set.
3. **The `code` was read with hardcoded offsets** (`href.substring(41)`), which only works for
   `http://localhost:8080/MyDBoxClient/?code=`. It is now read with `URLSearchParams`, so any
   host works. The code is also removed from the address bar after use, because it is single-use.
4. **Errors were invisible.** On any Dropbox 4xx the Java code threw, the servlet returned 500,
   and the page showed only `alert(500)`. Dropbox's JSON error (for example `missing_scope` or
   `expired_access_token`) is now passed through with its real status and shown in the alert.
5. **Credentials** were hardcoded. They now come from environment variables.

Not tested against the live Dropbox API (no app credentials in this repo). The Java was
compile-checked only.

## Setup

1. In the [Dropbox App Console](https://www.dropbox.com/developers/apps), open your app:
   - **Permissions:** enable `account_info.read`, `files.content.write` and
     `file_requests.read`, then press Submit. Tokens issued before the change won't have the new
     scopes, so press Connect again.
   - **Redirect URIs:** add `http://localhost:8080/MyDBoxClient/` (and the Azure URL if you deploy there).
2. Set environment variables for Tomcat (for example in `bin/setenv.bat`, or in the Eclipse server
   launch configuration):
   ```
   set DROPBOX_APP_KEY=your_app_key
   set DROPBOX_APP_SECRET=your_app_secret
   rem optional, needed behind a proxy (Azure), must match the console exactly:
   set DROPBOX_REDIRECT_URI=https://<site>.azurewebsites.net/
   ```
3. `mvn package` and deploy `target/MyDBoxClient-0.0.1-SNAPSHOT.war` to Tomcat 9 (`javax.servlet`,
   not Tomcat 10+). Then open `http://localhost:8080/MyDBoxClient/`.

"Get List" shows *file requests* (links you made so other people can upload files into your
Dropbox), not the files in a folder. An account that never created one gets "No file requests
found". Listing folder contents would be `2/files/list_folder`.

The legacy `*_` methods at the bottom of `ClientMediator` target Dropbox API v1, which Dropbox
retired. Nothing calls them.
