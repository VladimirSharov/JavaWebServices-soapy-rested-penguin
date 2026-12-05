package myDBoxClientMediator;

/**
 * Decides what may be uploaded from the user's computer. Never trust what the browser says:
 * the file name and its extension are just text the user chose. The content decides.
 */
final class UploadGatekeeper {

	static final int MAX_BYTES = 10 * 1024 * 1024;   // 10 MB

	private UploadGatekeeper() {
	}

	/**
	 * Looks at the first bytes ("magic number") of the file. Every PNG starts with the same 8 bytes,
	 * every JPEG with FF D8 FF, and so on. Returns the file extension to use, or null if it is not
	 * one of the allowed image types.
	 */
	static String detectImageType(byte[] data) {
		if (startsWith(data, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) return "png";
		if (startsWith(data, 0xFF, 0xD8, 0xFF)) return "jpg";
		if (startsWith(data, 'G', 'I', 'F', '8')) return "gif";
		if (startsWith(data, 'R', 'I', 'F', 'F') && data.length >= 12
				&& data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') return "webp";
		return null;
	}

	/**
	 * Java bytes are signed (-128..127): the byte 0x89 is stored as -119, so comparing it with 0x89
	 * directly is false. "& 0xFF" turns the byte back into 0..255 before comparing.
	 */
	private static boolean startsWith(byte[] data, int... signature) {
		if (data.length < signature.length) return false;
		for (int i = 0; i < signature.length; i++) {
			if ((data[i] & 0xFF) != signature[i]) return false;
		}
		return true;
	}

	/**
	 * Makes a file name safe to use as a Dropbox path: no folders ("../"), only letters, digits,
	 * '.', '-' and '_', no leading dot, limited length, and the extension of the REAL type.
	 */
	static String safeFileName(String original, String type) {
		String name = original == null ? "" : original;
		name = name.replaceAll(".*[/\\\\]", "");          // drop any folder part
		name = name.replaceAll("[^A-Za-z0-9._-]", "_");     // anything else becomes _
		int dot = name.lastIndexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name;
		base = base.replaceAll("^[._]+", "");               // no hidden files, no leading dots
		if (base.isEmpty()) base = "upload";
		if (base.length() > 80) base = base.substring(0, 80);
		return base + "." + type;
	}
}
