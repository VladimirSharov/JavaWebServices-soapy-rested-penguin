package ws;

import java.net.URL;

import javax.xml.namespace.QName;

import jakarta.xml.ws.Service;
import jakarta.xml.ws.soap.SOAPFaultException;

/**
 * THE CLIENT: calls the running service over the network.
 * It reads the WSDL, builds a proxy object, and from then on a remote call looks like a normal
 * method call: service.add(2, 40) is sent as a SOAP XML message over HTTP.
 *
 * Start the service (Exporter) first, then run this in a second terminal.
 *
 * Simplification: this client reuses the server's AddService interface. A real client in another
 * company would not have it. It would generate its own copy from the WSDL with wsimport, which is
 * what the root NumberConversion project does.
 */
public class Client {

	public static void main(String[] args) throws Exception {
		URL wsdl = new URL("http://localhost:8080/MySimpleWS/addService?wsdl");
		QName serviceName = new QName("http://ws/", "AddServiceImplService");
		AddService service = Service.create(wsdl, serviceName).getPort(AddService.class);

		System.out.println("add(2, 40) = " + service.add(2, 40));

		// EXERCISE step 3: call the new operation here and print the result

		// EXERCISE step 4: call it so that it fails, and catch the SOAP fault
	}

}
