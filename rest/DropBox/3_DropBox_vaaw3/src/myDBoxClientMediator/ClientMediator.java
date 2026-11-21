package myDBoxClientMediator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ClientMediator {

	// Credentials come from the environment so they are never committed.
	// Set them in Tomcat (setenv.bat / Run Configuration) or in Azure App Settings.
	private static final String APP_KEY = envOr("DROPBOX_APP_KEY", "");
	private static final String APP_SECRET = envOr("DROPBOX_APP_SECRET", "");

	private String queryResult;
	private int status = 200;

	// The SAME redirect URI must be used in the authorize step and in the token
	// step, and it must be registered in the Dropbox App Console.
	private final String redirectURI;

	public ClientMediator(String redirectURI){
		this.redirectURI = redirectURI;
		System.out.println("Mediator, redirect URI: " + redirectURI);
	}

	private static String envOr(String name, String fallback) {
		String value = System.getenv(name);
		return (value == null || value.isEmpty()) ? fallback : value;
	}

	private void requireCredentials() throws IOException {
		if (APP_KEY.isEmpty() || APP_SECRET.isEmpty()) {
			throw new IOException("DROPBOX_APP_KEY / DROPBOX_APP_SECRET environment variables are not set");
		}
	}

	/**
	 * Reads the body of a Dropbox response. On an HTTP error Dropbox puts a JSON
	 * error description in the error stream; it is returned instead of throwing,
	 * so the page can show why the call failed.
	 */
	private void readResponse(HttpURLConnection connection) throws IOException {
		status = connection.getResponseCode();
		InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
		StringBuilder response = new StringBuilder();
		if (stream != null) {
			try (BufferedReader in = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
				String inputLine;
				while ((inputLine = in.readLine()) != null) {
					response.append(inputLine);
				}
			}
		}
		String body = response.toString();
		if (status >= 400 && !body.trim().startsWith("{")) {
			// Some Dropbox errors are plain text; wrap them so the page can JSON.parse them.
			body = "{\"error\": \"HTTP " + status + "\", \"error_summary\": \""
					+ body.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
		}
		System.out.println("Dropbox HTTP " + status + ": " + body);
		queryResult = body;
	}

	private void postJson(String endpoint, String accessToken, String json) throws IOException {
		byte[] content = json.getBytes(StandardCharsets.UTF_8);
		HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
		try {
			connection.setDoOutput(true);
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Bearer " + accessToken);
			connection.setRequestProperty("Content-Type", "application/json");
			connection.setRequestProperty("Content-Length", String.valueOf(content.length));
			try (OutputStream out = connection.getOutputStream()) {
				out.write(content);
			}
			readResponse(connection);
		} finally {
			connection.disconnect();
		}
	}

	public void sendRequest(String str) throws URISyntaxException, IOException {
		requireCredentials();
		URI uri=new URI("https://www.dropbox.com/oauth2/authorize");
		StringBuilder requestUri=new StringBuilder(uri.toString());
		requestUri.append("?client_id=");
		requestUri.append(URLEncoder.encode(APP_KEY,"UTF-8"));
		requestUri.append("&response_type=");
		requestUri.append(URLEncoder.encode("code","UTF-8"));
		requestUri.append("&redirect_uri=");
		requestUri.append(URLEncoder.encode(redirectURI,"UTF-8"));

		System.out.println("RequestURL : " + requestUri);
		status = 200;
		queryResult=requestUri.toString();
	}

	public void accessToken(String str) throws URISyntaxException, IOException {
		requireCredentials();
		String code = ""+str; //code get from previous step
		StringBuilder tokenUri=new StringBuilder("code=");
		tokenUri.append(URLEncoder.encode(code,"UTF-8"));
		tokenUri.append("&grant_type=");
		tokenUri.append(URLEncoder.encode("authorization_code","UTF-8"));
		tokenUri.append("&client_id=");
		tokenUri.append(URLEncoder.encode(APP_KEY,"UTF-8"));
		tokenUri.append("&client_secret=");
		tokenUri.append(URLEncoder.encode(APP_SECRET,"UTF-8"));
		tokenUri.append("&redirect_uri=");
		tokenUri.append(URLEncoder.encode(redirectURI,"UTF-8"));

		byte[] content = tokenUri.toString().getBytes(StandardCharsets.UTF_8);
		URL url=new URL("https://api.dropbox.com/oauth2/token");
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		try {
			connection.setDoOutput(true);
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
			connection.setRequestProperty("Content-Length", String.valueOf(content.length));
			try (OutputStream out = connection.getOutputStream()) {
				out.write(content);
			}
			readResponse(connection);
		} finally {
			connection.disconnect();
		}
	}

	public void getAccountInfo(String str, String str2) throws URISyntaxException, IOException {
		String access_token = ""+str;
		String account_id = ""+str2;
		postJson("https://api.dropboxapi.com/2/users/get_account", access_token,
				"{\"account_id\": \""+account_id+"\"}");
	}

	public void uploadFile(String token, String path)  throws URISyntaxException, IOException {
		System.out.println("path is : "+path);

		String access_token = ""+token;
		String sourcePath = ""+path; //required file path on local file system
		Path pathFile = Paths.get(sourcePath);
		byte[] data = Files.readAllBytes(pathFile);

		String content = "{\"path\": \"/MyDBoxClient_App01_files/images/image_initial_uploaded.png\",\"mode\": \"add\",\"autorename\": true,\"mute\": false,\"strict_conflict\": false}";
		URL url=new URL("https://content.dropboxapi.com/2/files/upload");
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		try {
			connection.setDoOutput(true);
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Authorization", "Bearer "+access_token);
			connection.setRequestProperty("Content-Type", "application/octet-stream");
			connection.setRequestProperty("Dropbox-API-Arg", content);
			connection.setRequestProperty("Content-Length", String.valueOf(data.length));
			try (OutputStream outputStream = connection.getOutputStream()) {
				outputStream.write(data);
			}
			readResponse(connection);
		} finally {
			connection.disconnect();
		}
	}

	/**
	 * Lists the file requests of the account (file_requests/list_v2).
	 * Requires the "file_requests.read" permission in the Dropbox App Console;
	 * without it Dropbox answers 401 "missing_scope".
	 */
	public void listFileRequests(String token) throws URISyntaxException, IOException {
		postJson("https://api.dropboxapi.com/2/file_requests/list_v2", "" + token, "{\"limit\": 1000}");
	}

	public int getStatus(){
		return status;
	}

	// ---------------------------------------------------------------------
	// Legacy Dropbox API v1 attempts below. API v1 was retired by Dropbox, so
	// these are not called from the servlet; kept for reference only.
	// ---------------------------------------------------------------------
    
	public void getAccountInfo_(String str) throws URISyntaxException, IOException {	
		
		System.out.println("-----IN account info--------");			
				
				
				
				    String access_token = ""+str; 
				    StringBuilder accountInfoUri=new StringBuilder("https://api.dropbox.com/1/account/info");
				    accountInfoUri.append("?access_token=");
			        accountInfoUri.append(URLEncoder.encode(access_token,"UTF-8"));
			        URL url=new URL(accountInfoUri.toString());
			        
			        
			        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			        try {
			        	
			            connection.setRequestMethod("GET");
			 //           InputStreamReader inputStreamReader=new InputStreamReader(connection.getInputStream());
			 //           String responseDropBox=inputStreamReader.toString();
			 //           System.out.println(responseDropBox);
			//responseDropBox contains result JSON from Dropbox is something like:
			//  {"access_token": "<access token>", "token_type": "Bearer", "uid": "<user ID>"}
			            
			            
			            
			            BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()));
			    		String inputLine;
			    		StringBuffer response = new StringBuffer();

			    		while ((inputLine = in.readLine()) != null) {
			    			response.append(inputLine);
			    		}
			    		in.close();

			    		//print result
			    		System.out.println(response.toString());
			    		queryResult=response.toString();        
			            
			  
			        } finally {
			            connection.disconnect();
			        }
				
				                
				            
				       
				   
			}
	
	public void uploadFile_(String token, String path) throws URISyntaxException, IOException {	
		
		System.out.println("-----IN upload--------");			
				
		System.out.println("path is : "+path);						
		
			String access_token = ""+token; 
			String sourcePath = ""+path; //required file path on local file system
			Path pathFile = Paths.get(sourcePath);
			byte[] data = Files.readAllBytes(pathFile);
//			URL url = new URL("https://api-content.dropbox.com/1/files_put/${root}/${destinationPath}?access_token=${access_token}");
			
			
			
	        StringBuilder accountInfoUri=new StringBuilder("https://api-content.dropbox.com/1/files_put/dropbox/MyFirstDApp_files/images/image_initial_uploaded.png");
	        accountInfoUri.append("?access_token=");
	        accountInfoUri.append(URLEncoder.encode(access_token,"UTF-8"));
	        URL url=new URL(accountInfoUri.toString());
		
		
		
				
				   
			        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
			        try {
			            connection.setDoOutput(true);
			            connection.setRequestMethod("PUT");
			            connection.setRequestProperty("Content-Type", "mime/type");
			            connection.setRequestProperty("Content-Length", String.valueOf(data.length));
			            OutputStream outputStream = connection.getOutputStream();
			            outputStream.write(data);
			            outputStream.flush();
			            
			                     
			            
			            
			            BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()));
			    		String inputLine;
			    		StringBuffer response = new StringBuffer();

			    		while ((inputLine = in.readLine()) != null) {
			    			response.append(inputLine);
			    		}
			    		in.close();

			    		//print result
			    		System.out.println(response.toString());
			    		queryResult=response.toString();        
			            
			 
			        } finally {
			            connection.disconnect();
			        }
				
				                
				             
				       
				   
			}
	
	public void listFilesRequests_(String token) throws URISyntaxException, IOException {
	    System.out.println("-----IN listFilesRequests_--------");

	    String access_token = "" + token;

	    StringBuilder accountInfoUri = new StringBuilder("https://api.dropboxapi.com/2/file_requests/list_v2");
	    accountInfoUri.append("?access_token=");
	    accountInfoUri.append(URLEncoder.encode(access_token, "UTF-8"));
	    URL url = new URL(accountInfoUri.toString());

	    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
	    try {
	        connection.setDoOutput(true);
	        connection.setRequestMethod("POST");
	        connection.setRequestProperty("Content-Type", "application/json");

	        BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()));
	        String inputLine;
	        StringBuffer response = new StringBuffer();

	        while ((inputLine = in.readLine()) != null) {
	            response.append(inputLine);
	        }
	        in.close();

	        // Print result
	        System.out.println(response.toString());

	        // Extract and store destination values in a variable
	        String destinations = "";

	        // Extract destination values manually (assuming the response format)
	        String responseBody = response.toString();
	        int startIndex = responseBody.indexOf("\"destination\": \"");
	        while (startIndex != -1) {
	            int endIndex = responseBody.indexOf("\"", startIndex + 16);
	            if (endIndex != -1) {
	                String destination = responseBody.substring(startIndex + 16, endIndex);
	                destinations += destination + "\n";
	                startIndex = responseBody.indexOf("\"destination\": \"", endIndex);
	            } else {
	                break;
	            }
	        }

	        queryResult = destinations;
	        System.out.println(response.toString());
    		queryResult=response.toString();        

	    } finally {
	        connection.disconnect();
	    }
	}


			
	
	public String getResult(){
	//	queryResult = "Done!";
		return queryResult;
	}
	
	
	
	
	
}
