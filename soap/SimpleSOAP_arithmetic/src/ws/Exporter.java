package ws;

import jakarta.xml.ws.Endpoint;

/** Starts the SOAP service. It keeps running until you press Ctrl+C. */
public class Exporter {

	public static void main(String[] args) {
		String address = "http://localhost:8080/MySimpleWS/addService";
		Endpoint.publish(address, new AddServiceImpl());
		System.out.println("Service running. Contract (WSDL): " + address + "?wsdl");
		System.out.println("Press Ctrl+C to stop.");
	}

}
