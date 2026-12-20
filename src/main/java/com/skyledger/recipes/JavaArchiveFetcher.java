package com.skyledger.recipes;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Downloads with the JDK HttpClient (no extra dependency). GitHub archive links redirect, so redirects are followed. */
public final class JavaArchiveFetcher implements ArchiveFetcher {

	private final HttpClient client;
	private final String userAgent;

	public JavaArchiveFetcher(String userAgent) {
		this.userAgent = userAgent;
		this.client = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.followRedirects(HttpClient.Redirect.NORMAL)
				.connectTimeout(Duration.ofSeconds(15))
				.build();
	}

	@Override
	public InputStream open(String url) throws IOException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofMinutes(3))
				.header("User-Agent", userAgent)
				.GET()
				.build();
		try {
			HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
			if (response.statusCode() != 200) {
				response.body().close();
				throw new IOException("HTTP " + response.statusCode() + " from " + URI.create(url).getHost());
			}
			return response.body();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("The download was interrupted", e);
		}
	}
}
