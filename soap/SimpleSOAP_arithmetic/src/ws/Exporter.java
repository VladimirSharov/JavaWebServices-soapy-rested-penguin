package ws;

import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import jakarta.xml.ws.Endpoint;

/** Starts the SOAP service. Press Enter in this terminal to stop it. */
public class Exporter {

	// The SOAP library logs a ~30-line stack trace for every fault (e.g. divide by zero).
	// Replace it with one short line. Kept in a field so the logger setting isn't garbage-collected.
	private static final Logger FAULT_LOG = Logger.getLogger("com.sun.xml.ws.server.sei.TieHandler");

	public static void main(String[] args) throws Exception {
		FAULT_LOG.setUseParentHandlers(false);
		FAULT_LOG.addHandler(new Handler() {
			@Override public void publish(LogRecord record) {
				System.out.println("SOAP fault sent to client: " + record.getMessage() + "   (Enter = stop server)");
			}
			@Override public void flush() { }
			@Override public void close() { }
		});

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
