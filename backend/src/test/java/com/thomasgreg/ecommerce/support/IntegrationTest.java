package com.thomasgreg.ecommerce.support;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import com.thomasgreg.ecommerce.TestcontainersConfiguration;

/**
 * Full application against a real PostgreSQL 17 (Testcontainers). Every test class that uses exactly
 * this annotation shares one cached context, so the container starts once per test run.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = {
		"app.jwt.secret=test-only-secret-with-at-least-32-characters!",
		"app.bootstrap.admin-email=admin@test.local",
		"app.bootstrap.admin-password=Admin-Password-123"
})
public @interface IntegrationTest {
}
