package ws;

import jakarta.xml.ws.Endpoint;

/** Starts the SOAP service. Press Enter in this terminal to stop it. */
public class Exporter {

	public static void main(String[] args) throws Exception {
		String address = "http://localhost:8080/MySimpleWS/addService";
		Endpoint endpoint = Endpoint.publish(address, new AddServiceImpl());
		System.out.println("Service running. Contract (WSDL): " + address + "?wsdl");
		System.out.println("Press Enter to stop.");

		// Wait for Enter, then shut down cleanly so port 8080 is released.
		// (Ctrl+C can stop Maven but leave this separate Java process running.)
		System.in.read();
		endpoint.stop();
		System.out.println("Service stopped.");
	}

}
