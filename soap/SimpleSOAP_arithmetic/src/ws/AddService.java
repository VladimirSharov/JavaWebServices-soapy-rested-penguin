package ws;

import jakarta.jws.WebService;

/**
 * THE CONTRACT.
 * Every method declared here becomes an "operation" in the WSDL, the public description of the
 * service: http://localhost:8080/MySimpleWS/addService?wsdl
 * The server must implement these methods (AddServiceImpl), and clients can call them (Client).
 */
@WebService
public interface AddService {

	int add(int a, int b);

	// EXERCISE step 1: declare the new operation here (one line, like add above)

}
