import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Container healthcheck: exits 0 only if the readiness probe answers 200. The runtime image has no curl or
 * wget (and no extra packages are installed just for this), so the check is a tiny precompiled Java class.
 */
public final class HealthCheck {

	public static void main(String[] args) throws Exception {
		String url = args.length > 0 ? args[0] : "http://localhost:8080/actuator/health/readiness";
		HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
		HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(3)).build();
		try {
			System.exit(client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200 ? 0 : 1);
		}
		catch (Exception e) {
			System.exit(1);
		}
	}

}
