package myDBoxClientMediator;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The mediator between the page (myJS.js) and Dropbox. The page sends reqType = credStatus, credSet,
 * connect, token, status, disconnect, account, uploadSamples, uploadFile, list or thumb.
 *
 * The Dropbox access token is kept in the user's server-side session. The page never sees it, and a
 * page reload keeps the user connected until the token expires.
 */
@WebServlet("/DBoxClientMediator")
public class DBoxClientMediator extends HttpServlet {
	private static final long serialVersionUID = 1L;

	/** Where uploads go, inside the app's own folder in Dropbox (Apps/<app name>/images). */
	private static final String DEST_FOLDER = "/images";

	/** The sample images bundled in WebContent/samples/. Only these names can be uploaded from the server. */
	private static final List<String> SAMPLES = List.of(
			"penguin.png", "cat.png", "fish.png", "penguin.jpg", "cat.jpg", "fish.jpg");

	/** File names as Dropbox may store them (autorename adds " (1)"); used to validate thumbnail requests. */
	private static final String LISTED_NAME = "[A-Za-z0-9._() -]{1,120}";

	// Session attribute names
	private static final String S_TOKEN = "dropboxToken";
	private static final String S_EXPIRES = "tokenExpiresAt";
	private static final String S_ACCOUNT = "accountId";
	private static final String S_NAME = "displayName";
	private static final String S_STATE = "oauthState";

	private static final SecureRandom RANDOM = new SecureRandom();

	/**
	 * Only thumbnails may be fetched with GET (an <img src> can only do GET). Every other action
	 * needs POST plus the X-Tether header (checked in doPost): another website can open links or
	 * submit forms to this app, and some browsers (Firefox) even send the session cookie along,
	 * but a website can't add a custom header to a request to another site.
	 */
	@Override
	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		if ("thumb".equals(request.getParameter("reqType"))) {
			doPost(request, response);
		} else {
			writeError(response, 405, "Use POST for this request.");
		}
	}

	@Override
	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		String reqType = request.getParameter("reqType");
		// Cross-site request forgery protection: only our own page sends this header.
		if (!"thumb".equals(reqType) && !"1".equals(request.getHeader("X-Tether"))) {
			writeError(response, 403, "Missing X-Tether header (requests must come from the Tether page).");
			return;
		}
		HttpSession session = request.getSession();
		ClientMediator dropbox = new ClientMediator(redirectUri(request));

		try {
			if ("credStatus".equals(reqType)) {
				writeJson(response, 200, credentialsStatus());
			} else if ("credSet".equals(reqType)) {
				setCredentials(request, response);
			} else if ("connect".equals(reqType)) {
				connect(session, dropbox, response);
			} else if ("token".equals(reqType)) {
				finishLogin(request, session, dropbox, response);
			} else if ("status".equals(reqType)) {
				writeJson(response, 200, status(session));
			} else if ("disconnect".equals(reqType)) {
				disconnect(session, dropbox, response);
			} else if ("account".equals(reqType)) {
				account(session, dropbox, response);
			} else if ("uploadSamples".equals(reqType)) {
				uploadSamples(request, session, dropbox, response);
			} else if ("uploadFile".equals(reqType)) {
				uploadFile(request, session, dropbox, response);
			} else if ("list".equals(reqType)) {
				list(session, dropbox, response);
			} else if ("thumb".equals(reqType)) {
				thumbnail(request, session, dropbox, response);
			} else {
				writeError(response, 400, "Unknown reqType: " + reqType);
			}
		} catch (IOException | RuntimeException e) {
			// Details (file paths etc.) go to the server log only, not to the browser.
			e.printStackTrace();
			writeError(response, 500, "Server error (" + e.getClass().getSimpleName() + "), see server log");
		}
	}

	// ---------------------------------------------------------------- card 0: app credentials

	/** Whether the app key/secret are set, where from, and whether Dropbox accepts them. Never the values. */
	private JSONObject credentialsStatus() throws IOException {
		if (!AppCredentials.isSet()) {
			return new JSONObject().put("set", false);
		}
		if ("unchecked".equals(AppCredentials.check())) {
			int status = ClientMediator.checkApp(AppCredentials.key(), AppCredentials.secret());
			if (status == 200) {
				AppCredentials.setCheck("ok");
			} else if (status == 400 || status == 401) {
				AppCredentials.setCheck("invalid");
			}
			// other answers (Dropbox unreachable etc.) stay "unchecked" and are retried next time
		}
		return new JSONObject().put("set", true).put("source", AppCredentials.source())
				.put("check", AppCredentials.check());
	}

	/**
	 * Card 0 form: use an app key + secret entered on the page. Only from this computer, only if
	 * Dropbox confirms them, and only in memory (they're gone when the server stops).
	 */
	private void setCredentials(HttpServletRequest request, HttpServletResponse response) throws IOException {
		if (!isFromThisComputer(request)) {
			writeError(response, 403, "App credentials can only be changed from this computer.");
			return;
		}
		String key = trimmed(request.getParameter("key"));
		String secret = trimmed(request.getParameter("secret"));
		if (!key.matches("[A-Za-z0-9]{5,100}") || !secret.matches("[A-Za-z0-9]{5,100}")) {
			writeError(response, 400, "App key and secret are letters and digits only (copy them from the App Console).");
			return;
		}
		int status = ClientMediator.checkApp(key, secret);
		if (status == 200) {
			AppCredentials.useFromPage(key, secret);
			writeJson(response, 200, credentialsStatus());
		} else if (status == 400 || status == 401) {
			writeError(response, 400, "Dropbox rejected this app key / secret. Nothing was changed.");
		} else {
			writeError(response, 502, "Couldn't reach Dropbox to check them (HTTP " + status + "). Nothing was changed.");
		}
	}

	/** True for 127.0.0.1, ::1 and other loopback addresses, in whatever notation the server reports them. */
	private static boolean isFromThisComputer(HttpServletRequest request) {
		String remote = request.getRemoteAddr();
		if (remote == null) return false;
		remote = remote.replace("[", "").replace("]", "");
		int zone = remote.indexOf('%');
		if (zone >= 0) remote = remote.substring(0, zone);
		try {
			return java.net.InetAddress.getByName(remote).isLoopbackAddress();   // an IP literal: no DNS lookup
		} catch (java.net.UnknownHostException e) {
			return false;
		}
	}

	private static String trimmed(String value) {
		return value == null ? "" : value.trim();
	}

	// ---------------------------------------------------------------- login and status

	/** Step 1: send the browser to the Dropbox login page. */
	private void connect(HttpSession session, ClientMediator dropbox, HttpServletResponse response) throws IOException {
		if (!ClientMediator.hasCredentials()) {
			writeError(response, 500, "The Dropbox app key and secret are not set on the server. "
					+ "Start the app with run-dropbox.ps1 and a filled-in .env (see .env.example).");
			return;
		}
		byte[] random = new byte[24];
		RANDOM.nextBytes(random);
		String state = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
		session.setAttribute(S_STATE, state);
		writeJson(response, 200, new JSONObject().put("url", dropbox.authorizeUrl(state)));
	}

	/** Step 2: Dropbox sent the user back with ?code=...&state=...; exchange the code for a token. */
	private void finishLogin(HttpServletRequest request, HttpSession session, ClientMediator dropbox,
			HttpServletResponse response) throws IOException {
		String code = request.getParameter("code");
		String state = request.getParameter("state");
		Object expected = session.getAttribute(S_STATE);
		session.removeAttribute(S_STATE);
		// The state must be the one this session created; otherwise someone else started this login.
		if (code == null || expected == null || !expected.equals(state)) {
			writeError(response, 400, "Login check failed (state mismatch). Press Connect again.");
			return;
		}

		dropbox.accessToken(code);
		if (dropbox.getStatus() >= 400) {
			forwardError(response, dropbox, session);
			return;
		}
		JSONObject token = new JSONObject(dropbox.getResult());
		String accessToken = token.getString("access_token");
		long expiresIn = token.optLong("expires_in", 4 * 60 * 60);
		String accountId = token.optString("account_id", "");
		session.setAttribute(S_TOKEN, accessToken);
		session.setAttribute(S_EXPIRES, System.currentTimeMillis() + expiresIn * 1000);
		session.setAttribute(S_ACCOUNT, accountId);

		// Look up the display name once, for the status line.
		dropbox.getAccountInfo(accessToken, accountId);
		if (dropbox.getStatus() == 200) {
			JSONObject account = new JSONObject(dropbox.getResult());
			session.setAttribute(S_NAME, account.optJSONObject("name") == null ? ""
					: account.getJSONObject("name").optString("display_name", ""));
		}
		writeJson(response, 200, status(session));
	}

	private JSONObject status(HttpSession session) {
		String token = validToken(session);
		if (token == null) {
			return new JSONObject().put("connected", false);
		}
		long secondsLeft = ((Long) session.getAttribute(S_EXPIRES) - System.currentTimeMillis()) / 1000;
		Object name = session.getAttribute(S_NAME);
		return new JSONObject().put("connected", true).put("name", name == null ? "" : name)
				.put("expiresInSeconds", secondsLeft);
	}

	private void disconnect(HttpSession session, ClientMediator dropbox, HttpServletResponse response) throws IOException {
		String token = validToken(session);
		if (token != null) {
			dropbox.revoke(token);   // best effort; the session is cleared either way
		}
		session.invalidate();
		writeJson(response, 200, new JSONObject().put("connected", false));
	}

	/** The session's token, or null if there is none or it has expired. */
	private String validToken(HttpSession session) {
		Object token = session.getAttribute(S_TOKEN);
		Object expires = session.getAttribute(S_EXPIRES);
		if (token == null || expires == null || (Long) expires <= System.currentTimeMillis()) {
			clearToken(session);
			return null;
		}
		return (String) token;
	}

	private static void clearToken(HttpSession session) {
		session.removeAttribute(S_TOKEN);
		session.removeAttribute(S_EXPIRES);
		session.removeAttribute(S_NAME);
	}

	/** Writes a 401 "connect again" answer and returns null when not connected. */
	private String requireToken(HttpSession session, HttpServletResponse response) throws IOException {
		String token = validToken(session);
		if (token == null) {
			writeJson(response, 401, new JSONObject().put("error", "Not connected, or the token has expired.")
					.put("reconnect", true));
		}
		return token;
	}

	// ---------------------------------------------------------------- Dropbox actions

	private void account(HttpSession session, ClientMediator dropbox, HttpServletResponse response) throws IOException {
		String token = requireToken(session, response);
		if (token == null) return;
		dropbox.getAccountInfo(token, (String) session.getAttribute(S_ACCOUNT));
		forward(response, dropbox, session);
	}

	/** Uploads the chosen bundled sample images (names=penguin.png,cat.png,...). */
	private void uploadSamples(HttpServletRequest request, HttpSession session, ClientMediator dropbox,
			HttpServletResponse response) throws IOException {
		String names = request.getParameter("names");
		if (names == null || names.isEmpty()) {
			writeError(response, 400, "Choose at least one sample image.");
			return;
		}
		List<String> chosen = List.of(names.split(","));
		for (String name : chosen) {
			if (!SAMPLES.contains(name)) {   // only the bundled files, never a path from the browser
				writeError(response, 400, "Unknown sample: " + name);
				return;
			}
		}
		String token = requireToken(session, response);
		if (token == null) return;

		JSONArray results = new JSONArray();
		for (String name : chosen) {
			byte[] data;
			try (InputStream in = getServletContext().getResourceAsStream("/samples/" + name)) {
				data = in.readAllBytes();
			}
			dropbox.uploadBytes(token, data, DEST_FOLDER + "/" + name, "overwrite");
			if (dropbox.getStatus() >= 400) {
				forwardError(response, dropbox, session);
				return;
			}
			results.put(new JSONObject().put("name", name).put("ok", true));
		}
		writeJson(response, 200, new JSONObject().put("results", results));
	}

	/** Uploads a file the user chose on their computer. The request body is the file's bytes. */
	private void uploadFile(HttpServletRequest request, HttpSession session, ClientMediator dropbox,
			HttpServletResponse response) throws IOException {
		// The gatekeeper checks come first: cheap, and they don't need Dropbox.
		if (request.getContentLengthLong() > UploadGatekeeper.MAX_BYTES) {
			writeError(response, 413, "The file is larger than 10 MB.");
			return;
		}
		byte[] data = readLimited(request.getInputStream(), UploadGatekeeper.MAX_BYTES);
		if (data == null) {
			writeError(response, 413, "The file is larger than 10 MB.");
			return;
		}
		String type = UploadGatekeeper.detectImageType(data);
		if (type == null) {
			writeError(response, 415, "Not a PNG, JPEG, GIF or WebP image (checked by content, not by name).");
			return;
		}
		String safeName = UploadGatekeeper.safeFileName(request.getParameter("name"), type);

		String token = requireToken(session, response);
		if (token == null) return;
		dropbox.uploadBytes(token, data, DEST_FOLDER + "/" + safeName, "add");
		forward(response, dropbox, session);
	}

	/** Lists the upload folder. A folder that doesn't exist yet is just an empty list. */
	private void list(HttpSession session, ClientMediator dropbox, HttpServletResponse response) throws IOException {
		String token = requireToken(session, response);
		if (token == null) return;
		dropbox.listFolder(token, DEST_FOLDER);
		if (dropbox.getStatus() == 409 && dropbox.getResult().contains("not_found")) {
			writeJson(response, 200, new JSONObject().put("entries", new JSONArray()));
			return;
		}
		forward(response, dropbox, session);
	}

	/** Streams a JPEG preview of one file in the upload folder (used by <img src="...">). */
	private void thumbnail(HttpServletRequest request, HttpSession session, ClientMediator dropbox,
			HttpServletResponse response) throws IOException {
		String name = request.getParameter("name");
		if (name == null || !name.matches(LISTED_NAME) || name.contains("..")) {
			writeError(response, 400, "Invalid file name.");
			return;
		}
		String token = requireToken(session, response);
		if (token == null) return;
		byte[] image = dropbox.thumbnail(token, DEST_FOLDER + "/" + name);
		if (image == null) {
			forwardError(response, dropbox, session);
			return;
		}
		response.setContentType("image/jpeg");
		response.setHeader("Cache-Control", "private, max-age=300");
		response.getOutputStream().write(image);
	}

	// ---------------------------------------------------------------- helpers

	/** Passes Dropbox's answer (success or error) on to the page. */
	private void forward(HttpServletResponse response, ClientMediator dropbox, HttpSession session) throws IOException {
		if (dropbox.getStatus() >= 400) {
			forwardError(response, dropbox, session);
		} else {
			writeJson(response, dropbox.getStatus(), new JSONObject(dropbox.getResult()));
		}
	}

	/**
	 * A Dropbox error, passed on. 401 means the token expired, was revoked, or lacks a permission
	 * that was added later: forget it and tell the page to connect again.
	 */
	private void forwardError(HttpServletResponse response, ClientMediator dropbox, HttpSession session) throws IOException {
		JSONObject error = new JSONObject(dropbox.getResult());
		if (dropbox.getStatus() == 401) {
			clearToken(session);
			error.put("reconnect", true);
		}
		writeJson(response, dropbox.getStatus(), error);
	}

	/** Reads at most max bytes; returns null if the body is larger. */
	private static byte[] readLimited(InputStream in, int max) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int total = 0;
		int n;
		while ((n = in.read(buffer)) != -1) {
			total += n;
			if (total > max) return null;
			out.write(buffer, 0, n);
		}
		return out.toByteArray();
	}

	/**
	 * Dropbox sends the user back to this URI with ?code=... after login.
	 * DROPBOX_REDIRECT_URI overrides it (needed behind a proxy such as Azure, where the request
	 * arrives as http although the public site is https). Otherwise it is the application root,
	 * e.g. http://localhost:8080/MyDBoxClient/
	 */
	private String redirectUri(HttpServletRequest request) {
		String fromEnv = System.getenv("DROPBOX_REDIRECT_URI");
		if (fromEnv != null && !fromEnv.isEmpty()) {
			return fromEnv;
		}
		String url = request.getRequestURL().toString();
		return url.substring(0, url.length() - request.getServletPath().length()) + "/";
	}

	private static void writeJson(HttpServletResponse response, int status, JSONObject body) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(body.toString());
	}

	private static void writeError(HttpServletResponse response, int status, String message) throws IOException {
		writeJson(response, status, new JSONObject().put("error", message));
	}
}
