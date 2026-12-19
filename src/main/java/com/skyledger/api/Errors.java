package com.skyledger.api;

/** Turns any exception into text that always says what went wrong (some JDK exceptions have no message). */
public final class Errors {

	private Errors() {
	}

	public static String describe(Throwable e) {
		if (e instanceof ApiException && e.getMessage() != null) {
			return e.getMessage();
		}
		StringBuilder text = new StringBuilder(brief(e));
		Throwable cause = e.getCause();
		int depth = 0;
		while (cause != null && cause != e && depth++ < 3) {
			text.append(" <- ").append(brief(cause));
			cause = cause.getCause();
		}
		return text.toString();
	}

	private static String brief(Throwable e) {
		String message = e.getMessage();
		String name = e.getClass().getSimpleName();
		return message == null || message.isBlank() ? name : name + ": " + message;
	}
}
