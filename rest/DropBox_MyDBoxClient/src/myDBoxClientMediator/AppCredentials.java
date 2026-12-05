package myDBoxClientMediator;

/**
 * The Dropbox app key and secret. They start from the environment (.env via run-dropbox.ps1) and can
 * be replaced from the page (card 0). They're kept in memory only, never written to disk, and gone
 * when the server stops.
 */
final class AppCredentials {

	private static volatile String key = env("DROPBOX_APP_KEY");
	private static volatile String secret = env("DROPBOX_APP_SECRET");
	/** "env", "page", or "" when not set */
	private static volatile String source = (!key.isEmpty() && !secret.isEmpty()) ? "env" : "";
	/** "unchecked", "ok" or "invalid": the result of asking Dropbox (check/app) */
	private static volatile String check = "unchecked";

	private AppCredentials() {
	}

	private static String env(String name) {
		String value = System.getenv(name);
		return value == null ? "" : value.trim();
	}

	static String key() {
		return key;
	}

	static String secret() {
		return secret;
	}

	static boolean isSet() {
		return !key.isEmpty() && !secret.isEmpty();
	}

	static String source() {
		return source;
	}

	static String check() {
		return check;
	}

	static void setCheck(String result) {
		check = result;
	}

	/** Use values entered on the page (already confirmed by Dropbox). */
	static synchronized void useFromPage(String newKey, String newSecret) {
		key = newKey;
		secret = newSecret;
		source = "page";
		check = "ok";
	}
}
