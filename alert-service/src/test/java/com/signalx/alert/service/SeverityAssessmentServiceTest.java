package com.signalx.alert.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.signalx.alert.model.AlertSeverity;

class SeverityAssessmentServiceTest {

	private SeverityAssessmentService assessmentService;

	@BeforeEach
	void setUp() {
		assessmentService = new SeverityAssessmentService();
	}

	@Test
	void assessesCriticalIncidentTypesAndDescriptions() {
		assertEquals(AlertSeverity.CRITICAL, assessmentService.assess("FIRE", "Fire spreading"));
		assertEquals(AlertSeverity.CRITICAL, assessmentService.assess("EXPLOSION", "Blast reported"));
		assertEquals(AlertSeverity.CRITICAL, assessmentService.assess("LIFE_THREAT", "Person at risk"));
		assertEquals(AlertSeverity.CRITICAL, assessmentService.assess("SECURITY_BREACH", "Unauthorized access"));
		assertEquals(AlertSeverity.CRITICAL, assessmentService.assess("DATA_LOSS", "Records are missing"));
		assertEquals(AlertSeverity.CRITICAL,
			assessmentService.assess("UNKNOWN_TYPE", "A complete outage affects all customers"));
	}

	@Test
	void assessesHighIncidents() {
		assertEquals(AlertSeverity.HIGH, assessmentService.assess("SERVICE_OUTAGE", "Service is unavailable"));
		assertEquals(AlertSeverity.HIGH,
			assessmentService.assess("Flood", "Heavy rainfall is causing the river to rise"));
		assertEquals(AlertSeverity.HIGH, assessmentService.assess("UNKNOWN_TYPE", "Major incident"));
		assertEquals(AlertSeverity.HIGH, assessmentService.assess("UNKNOWN_TYPE", "Widespread impact"));
		assertEquals(AlertSeverity.HIGH, assessmentService.assess("UNKNOWN_TYPE", "Widespread failure"));
	}

	@Test
	void assessesMediumIncidents() {
		assertEquals(AlertSeverity.MEDIUM, assessmentService.assess("PERFORMANCE_ISSUE", "Slow response"));
		assertEquals(AlertSeverity.MEDIUM, assessmentService.assess("UNKNOWN_TYPE", "Intermittent errors"));
	}

	@Test
	void assessesLowImpactIncidents() {
		assertEquals(AlertSeverity.LOW, assessmentService.assess("INFORMATIONAL", "Routine notice"));
		assertEquals(AlertSeverity.LOW, assessmentService.assess("UNKNOWN_TYPE", "Cosmetic issue, no user impact"));
	}

	@Test
	void defaultsUnknownTypesToMedium() {
		assertEquals(AlertSeverity.MEDIUM, assessmentService.assess("NEW_INCIDENT_KIND", "Unexpected condition"));
	}

	@Test
	void normalizesCaseAndSeparatorsAndPrefersHigherSeverity() {
		assertEquals(AlertSeverity.CRITICAL,
			assessmentService.assess("  unknown-type ", " Minor report: COMPLETE-OUTAGE detected"));
	}

	@Test
	void treatsMissingAssessmentTextAsUnknown() {
		assertEquals(AlertSeverity.MEDIUM, assessmentService.assess(null, null));
	}

	@Test
	void matchesWholePhrasesRatherThanPartialWords() {
		assertEquals(AlertSeverity.MEDIUM,
			assessmentService.assess("UNKNOWN_TYPE", "A minority group reported an unexpected condition"));
	}
}
