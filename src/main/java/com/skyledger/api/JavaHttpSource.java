package com.skyledger.api;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.zip.GZIPInputStream;

/** {@link HttpSource} on top of the JDK's built-in HTTP client (no extra dependency). */
public final class JavaHttpSource implements HttpSource {

	private static final long MAX_BYTES = 64L * 1024 * 1024;

	private final HttpClient client = HttpClient.newBuilder()
			// HTTP/1.1 only: the JDK's HTTP/2 client can drop a long download with an exception that has no message.
			.version(HttpClient.Version.HTTP_1_1)
			.connectTimeout(Duration.ofSeconds(10))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();
	private final String userAgent;

	public JavaHttpSource(String userAgent) {
		this.userAgent = userAgent;
	}

	/** One request, with a single retry after a transport problem (not after an HTTP error answer). */
	@Override
	public String get(String url) throws IOException {
		try {
			return getOnce(url);
		} catch (ApiException e) {
			throw e;
		} catch (IOException first) {
			try {
				Thread.sleep(1500);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				throw first;
			}
			return getOnce(url);
		}
	}

	private String getOnce(String url) throws IOException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
				.timeout(Duration.ofSeconds(30))
				.header("User-Agent", userAgent)
				.header("Accept-Encoding", "gzip")
				.GET()
				.build();
		HttpResponse<InputStream> response;
		try {
			response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted while contacting " + url, e);
		}
		try (InputStream raw = response.body()) {
			if (response.statusCode() != 200) {
				long retryAfter = response.headers().firstValue("Retry-After").map(JavaHttpSource::parseSeconds).orElse(0L);
				throw new ApiException("HTTP " + response.statusCode() + " from " + url, response.statusCode(), retryAfter);
			}
			boolean gzip = response.headers().firstValue("Content-Encoding").orElse("").equalsIgnoreCase("gzip");
			try (InputStream in = gzip ? new GZIPInputStream(raw) : raw) {
				return new String(readLimited(in), StandardCharsets.UTF_8);
			}
		}
	}

	/** Retry-After as a number of seconds. A date form (allowed by HTTP) is ignored and counts as no hint. */
	private static long parseSeconds(String value) {
		try {
			return Math.max(0, Long.parseLong(value.trim()));
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static byte[] readLimited(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[16 * 1024];
		long total = 0;
		int read;
		while ((read = in.read(buffer)) != -1) {
			total += read;
			if (total > MAX_BYTES) {
				throw new ApiException("Answer is larger than " + MAX_BYTES + " bytes; refusing to read it");
			}
			out.write(buffer, 0, read);
		}
		return out.toByteArray();
	}
}
