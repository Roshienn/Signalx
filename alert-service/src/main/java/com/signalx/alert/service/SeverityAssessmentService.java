package com.signalx.alert.service;

import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.signalx.alert.model.AlertSeverity;

/**
 * Assigns severity using case-insensitive matches against normalized incident
 * types and descriptions. CRITICAL indicators are fires, explosions, safety
 * hazards, life threats, data loss/breaches, security breaches, and complete
 * or total outages. HIGH indicators are floods, outages, unavailable services,
 * major or widespread incidents, capacity exhaustion, and many affected users. MEDIUM
 * indicators are intermittent failures, performance issues, slow responses, degraded
 * performance, and elevated error rates. LOW indicators are minor,
 * informational, cosmetic, or explicitly no/low-impact issues. Matches are
 * evaluated in CRITICAL-to-LOW order, so stronger indicators win. Unknown
 * types with no matching description indicator default to MEDIUM.
 */
@Service
public class SeverityAssessmentService {

	private static final Set<String> CRITICAL_INDICATORS = Set.of(
		"fire",
		"explosion",
		"life threat",
		"safety hazard",
		"life threatening",
		"data loss",
		"data breach",
		"security breach",
		"complete outage",
		"complete outages",
		"total outage",
		"total outages");

	private static final Set<String> HIGH_INDICATORS = Set.of(
		"flood",
		"major",
		"widespread",
		"outage",
		"outages",
		"unavailable",
		"major degradation",
		"capacity exhaustion",
		"widespread failure",
		"widespread failures",
		"many users affected");

	private static final Set<String> MEDIUM_INDICATORS = Set.of(
		"intermittent",
		"performance issue",
		"performance issues",
		"slow response",
		"slow responses",
		"degraded performance",
		"elevated error rate",
		"elevated error rates");

	private static final Set<String> LOW_INDICATORS = Set.of(
		"minor",
		"informational",
		"cosmetic",
		"no impact",
		"no user impact",
		"low impact");

	public AlertSeverity assess(String incidentType, String description) {
		String type = normalize(incidentType);
		String details = normalize(description);

		if (matches(type, details, CRITICAL_INDICATORS)) {
			return AlertSeverity.CRITICAL;
		}
		if (matches(type, details, HIGH_INDICATORS)) {
			return AlertSeverity.HIGH;
		}
		if (matches(type, details, MEDIUM_INDICATORS)) {
			return AlertSeverity.MEDIUM;
		}
		if (matches(type, details, LOW_INDICATORS)) {
			return AlertSeverity.LOW;
		}
		return AlertSeverity.MEDIUM;
	}

	private static boolean matches(String incidentType, String description, Set<String> indicators) {
		return indicators.stream().anyMatch(indicator ->
			containsPhrase(incidentType, indicator) || containsPhrase(description, indicator));
	}

	private static boolean containsPhrase(String normalizedText, String phrase) {
		return (" " + normalizedText + " ").contains(" " + phrase + " ");
	}

	private static String normalize(String value) {
		if (value == null) {
			return "";
		}
		return value.toLowerCase(Locale.ROOT)
			.replaceAll("[^a-z0-9]+", " ")
			.trim();
	}
}
