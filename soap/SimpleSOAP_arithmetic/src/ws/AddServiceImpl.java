package ws;

import jakarta.jws.WebService;

/**
 * THE SERVER SIDE: the actual code that runs when a client calls an operation.
 * The SOAP library turns the incoming XML into the int parameters, and the returned int back
 * into XML. Here you only write plain Java.
 */
@WebService(endpointInterface = "ws.AddService")
public class AddServiceImpl implements AddService {

	@Override
	public int add(int a, int b) {
		return a + b;
	}

	@Override
	public int divide(int a, int b) {
		if (b == 0){
			throw new IllegalArgumentException("Cannot divide by zero");
		}
		return a/b;
	}

}
