package myDBoxClientMediator;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

/**
 * Talks to the Dropbox HTTP API. The servlet (DBoxClientMediator) creates one per request and keeps
 * the access token in the user's session; this class only makes the calls.
 */
public class ClientMediator {

	// The app key and secret live in AppCredentials (from .env, or entered on the page).

	private String queryResult;
	private int status = 200;

	// The SAME redirect URI must be used in the authorize step and in the token step,
	// and it must be registered in the Dropbox App Console.
	private final String redirectURI;

	public ClientMediator(String redirectURI) {
		this.redirectURI = redirectURI;
	}

	private static String enc(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	/** True if the app key and secret are set (their values are never shown). */
	public static boolean hasCredentials() {
		return AppCredentials.isSet();
	}

	private void requireCredentials() throws IOException {
		if (!AppCredentials.isSet()) {
			throw new IOException("The Dropbox app key / secret are not set");
		}
	}

	/**
	 * Asks Dropbox whether an app key + secret pair is valid (check/app uses "app authentication":
	 * no user login needed). Returns the HTTP status: 200 = valid, 400/401 = rejected.
	 */
	public static int checkApp(String key, String secret) throws IOException {
		String basic = java.util.Base64.getEncoder()
				.encodeToString((key + ":" + secret).getBytes(StandardCharsets.UTF_8));
		HttpURLConnection connection = (HttpURLConnection) new URL("https://api.dropboxapi.com/2/check/app").openConnection();
		try {
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Basic " + basic);
			connection.setRequestProperty("Content-Type", "application/json");
			send(connection, "{\"query\": \"tether\"}".getBytes(StandardCharsets.UTF_8));
			int status = connection.getResponseCode();
			System.out.println("Dropbox check/app: HTTP " + status);
			return status;
		} finally {
			connection.disconnect();
		}
	}

	/**
	 * Reads the body of a Dropbox response. On an HTTP error Dropbox puts an error description in
	 * the error stream; it is returned instead of throwing, so the page can show why a call failed.
	 */
	private void readResponse(HttpURLConnection connection) throws IOException {
		status = connection.getResponseCode();
		byte[] raw = readAll(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
		String body = new String(raw, StandardCharsets.UTF_8);
		if (status >= 400 && !body.trim().startsWith("{")) {
			// Some Dropbox errors are plain text; wrap them so the page can always parse JSON.
			body = new JSONObject().put("error", "HTTP " + status).put("error_summary", body).toString();
		}
		// Log errors in full (they say what is wrong), but never a successful body:
		// the token response contains the access token, and terminals and logs get copied around.
		if (status >= 400) {
			System.out.println("Dropbox HTTP " + status + ": " + body);
		} else {
			System.out.println("Dropbox HTTP " + status + " OK (" + body.length() + " bytes, not logged)");
		}
		queryResult = body;
	}

	private static byte[] readAll(InputStream stream) throws IOException {
		if (stream == null) return new byte[0];
		try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			in.transferTo(out);
			return out.toByteArray();
		}
	}

	private static void send(HttpURLConnection connection, byte[] body) throws IOException {
		connection.setDoOutput(true);
		connection.setRequestProperty("Content-Length", String.valueOf(body.length));
		try (OutputStream out = connection.getOutputStream()) {
			out.write(body);
		}
	}

	/** A Dropbox "RPC" call: JSON in, JSON out. */
	private void postJson(String endpoint, String accessToken, String json) throws IOException {
		HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
		try {
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Bearer " + accessToken);
			connection.setRequestProperty("Content-Type", "application/json");
			send(connection, json.getBytes(StandardCharsets.UTF_8));
			readResponse(connection);
		} finally {
			connection.disconnect();
		}
	}

	/** The Dropbox login page address. "state" is checked when the user comes back (protects against forged logins). */
	public String authorizeUrl(String state) throws IOException {
		requireCredentials();
		return "https://www.dropbox.com/oauth2/authorize?client_id=" + enc(AppCredentials.key())
				+ "&response_type=code&redirect_uri=" + enc(redirectURI) + "&state=" + enc(state);
	}

	/** Exchanges the single-use code from the login redirect for an access token. */
	public void accessToken(String code) throws IOException {
		requireCredentials();
		String form = "code=" + enc(code) + "&grant_type=authorization_code&client_id=" + enc(AppCredentials.key())
				+ "&client_secret=" + enc(AppCredentials.secret()) + "&redirect_uri=" + enc(redirectURI);
		HttpURLConnection connection = (HttpURLConnection) new URL("https://api.dropbox.com/oauth2/token").openConnection();
		try {
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
			send(connection, form.getBytes(StandardCharsets.UTF_8));
			readResponse(connection);
		} finally {
			connection.disconnect();
		}
	}

	public void getAccountInfo(String accessToken, String accountId) throws IOException {
		postJson("https://api.dropboxapi.com/2/users/get_account", accessToken,
				new JSONObject().put("account_id", accountId).toString());
	}

	/** Uploads bytes to a Dropbox path. mode "overwrite" replaces a file with the same name, "add" keeps both. */
	public void uploadBytes(String accessToken, byte[] data, String dropboxPath, String mode) throws IOException {
		String arg = new JSONObject().put("path", dropboxPath).put("mode", mode)
				.put("autorename", true).put("mute", false).toString();
		HttpURLConnection connection = (HttpURLConnection) new URL("https://content.dropboxapi.com/2/files/upload").openConnection();
		try {
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Bearer " + accessToken);
			connection.setRequestProperty("Content-Type", "application/octet-stream");
			connection.setRequestProperty("Dropbox-API-Arg", arg);
			send(connection, data);
			readResponse(connection);
		} finally {
			connection.disconnect();
		}
	}

	/** Lists a folder (needs the files.metadata.read permission). */
	public void listFolder(String accessToken, String folder) throws IOException {
		postJson("https://api.dropboxapi.com/2/files/list_folder", accessToken,
				new JSONObject().put("path", folder).toString());
	}

	/**
	 * A small JPEG preview of an image file. Dropbox converts formats browsers can't show (HEIC, TIFF).
	 * Returns the image bytes, or null on error (then getResult() has the error JSON).
	 */
	public byte[] thumbnail(String accessToken, String dropboxPath) throws IOException {
		String arg = new JSONObject()
				.put("resource", new JSONObject().put(".tag", "path").put("path", dropboxPath))
				.put("format", "jpeg").put("size", "w256h256").put("mode", "fitone_bestfit").toString();
		HttpURLConnection connection = (HttpURLConnection) new URL("https://content.dropboxapi.com/2/files/get_thumbnail_v2").openConnection();
		try {
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Bearer " + accessToken);
			connection.setRequestProperty("Dropbox-API-Arg", arg);
			// Without this, Java would send "application/x-www-form-urlencoded", which Dropbox rejects here.
			connection.setRequestProperty("Content-Type", "application/octet-stream");
			send(connection, new byte[0]);
			status = connection.getResponseCode();
			if (status == 200) {
				return readAll(connection.getInputStream());
			}
			readResponse(connection);
			return null;
		} finally {
			connection.disconnect();
		}
	}

	/** Ends the token at Dropbox, so it can't be used any more even if it leaked. */
	public void revoke(String accessToken) throws IOException {
		postJson("https://api.dropboxapi.com/2/auth/token/revoke", accessToken, "null");
	}

	public int getStatus() {
		return status;
	}

	public String getResult() {
		return queryResult;
	}
}
