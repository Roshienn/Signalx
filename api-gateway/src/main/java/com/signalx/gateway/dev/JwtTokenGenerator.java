package com.signalx.gateway.dev;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

public final class JwtTokenGenerator {

	private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(30);

	private JwtTokenGenerator() {
	}

	public static void main(String[] args) throws JOSEException {
		String encodedSecret = System.getenv("JWT_SECRET");
		if (encodedSecret == null || encodedSecret.isBlank()) {
			throw new IllegalStateException("Set JWT_SECRET to the Base64-encoded HS256 key");
		}

		byte[] secret = Base64.getDecoder().decode(encodedSecret);
		if (secret.length < 32) {
			throw new IllegalArgumentException("JWT_SECRET must decode to at least 32 bytes for HS256");
		}

		if (args.length > 1) {
			throw new IllegalArgumentException("Usage: JwtTokenGenerator [subject]");
		}
		String subject = args.length == 1 ? args[0] : "local-development";
		if (subject.isBlank()) {
			throw new IllegalArgumentException("JWT subject must not be blank");
		}

		Instant issuedAt = Instant.now();
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
			.subject(subject)
			.issueTime(Date.from(issuedAt))
			.expirationTime(Date.from(issuedAt.plus(TOKEN_LIFETIME)))
			.build();

		SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		token.sign(new MACSigner(new SecretKeySpec(secret, "HmacSHA256")));
		System.out.println(token.serialize());
	}
}
