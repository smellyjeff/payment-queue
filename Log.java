package com.paymentqueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared logger so the plain-Java classes do not depend on the mod entrypoint. */
final class Log {
	static final Logger LOGGER = LoggerFactory.getLogger("paymentqueue");

	private Log() {
	}
}
