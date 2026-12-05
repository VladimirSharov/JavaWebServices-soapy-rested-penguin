package myDBoxClientMediator;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;

/** Prints the app's address when the server has started, so it's easy to click in the terminal. */
@WebListener
public class StartupBanner implements ServletContextListener {

	@Override
	public void contextInitialized(ServletContextEvent event) {
		String url = "http://localhost:" + System.getProperty("jetty.http.port", "8080")
				+ event.getServletContext().getContextPath() + "/";
		// Small delay so the banner comes after Jetty's own "Started ..." lines.
		Thread banner = new Thread(() -> {
			try {
				Thread.sleep(1500);
			} catch (InterruptedException e) {
				return;
			}
			System.out.println();
			System.out.println("==============================================================");
			System.out.println("  Tether is running:  " + url);
			System.out.println("  Stop with Ctrl+C");
			System.out.println("==============================================================");
		});
		banner.setDaemon(true);
		banner.start();
	}

	@Override
	public void contextDestroyed(ServletContextEvent event) {
	}
}
