package myDBoxClientMediator;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URISyntaxException;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;


/**
 * Servlet implementation class DBoxClientMediator.
 * The page (myJS.js) sends reqType = doQuery (authorize URL), doQuery1 (token),
 * doQuery2 (account info), doQuery3 (upload image), doQuery4 (list file requests).
 */
@WebServlet("/DBoxClientMediator")
public class DBoxClientMediator extends HttpServlet {
	private static final long serialVersionUID = 1L;

	/** The only server file the upload button may send (until uploading from the computer exists). */
	private static final String UPLOADABLE_FILE = "images/image_initial.png";

	protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		doPost(request,response);
	}

	/**
	 * Dropbox sends the user back to this URI with ?code=... after authorization.
	 * DROPBOX_REDIRECT_URI overrides it (needed behind a proxy such as Azure, where the
	 * request arrives as http although the public site is https). Otherwise it is
	 * the application root, e.g. http://localhost:8080/MyDBoxClient/
	 */
	private String redirectUri(HttpServletRequest request) {
		String fromEnv = System.getenv("DROPBOX_REDIRECT_URI");
		if (fromEnv != null && !fromEnv.isEmpty()) {
			return fromEnv;
		}
		String url = request.getRequestURL().toString();
		return url.substring(0, url.length() - request.getServletPath().length()) + "/";
	}

	protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
		ClientMediator mediator = new ClientMediator(redirectUri(request));
		String reqType = request.getParameter("reqType");
		String access_token = request.getParameter("access_token");

		try {
			if ("doQuery".equals(reqType)) {
				mediator.sendRequest("");

			} else if ("doQuery1".equals(reqType)) {
				mediator.accessToken(request.getParameter("code"));

			} else if ("doQuery2".equals(reqType)) {
				mediator.getAccountInfo(access_token, request.getParameter("account_id"));

			} else if ("doQuery3".equals(reqType)) {
				// Never let the browser choose which server file to read: it could ask for
				// WEB-INF/web.xml or other internal files and upload them to its own Dropbox.
				String filePath = request.getParameter("filePath");
				if (!UPLOADABLE_FILE.equals(filePath)) {
					writeError(response, 400, "Only " + UPLOADABLE_FILE + " can be uploaded");
					return;
				}
				String fullPath = getServletContext().getRealPath("/" + UPLOADABLE_FILE);
				mediator.uploadFile(access_token, fullPath);

			} else if ("doQuery4".equals(reqType)) {
				mediator.listFileRequests(access_token);

			} else {
				writeError(response, 400, "Unknown reqType: " + reqType);
				return;
			}
		} catch (URISyntaxException | IOException e) {
			// Details (file paths etc.) go to the server log only, not to the browser.
			e.printStackTrace();
			writeError(response, 500, "Server error (" + e.getClass().getSimpleName() + "), see server log");
			return;
		}

		response.setStatus(mediator.getStatus());
		response.setCharacterEncoding("UTF-8");
		PrintWriter out = response.getWriter();
		out.write(mediator.getResult());
		out.flush();
		out.close();
	}

	private void writeError(HttpServletResponse response, int status, String message) throws IOException {
		String safe = message == null ? "" : message.replace("\\", "\\\\").replace("\"", "\\\"");
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write("{\"error\": \"" + safe + "\"}");
	}

}
