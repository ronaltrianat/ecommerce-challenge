# ADR-0002: Java 25 y Spring Boot 4.1

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Java 25 es LTS y ya estaba instalado. Spring Boot 4.1 trae Spring Framework 7, Hibernate 7, Spring Security 7 y Jackson 3 (paquete `tools.jackson`). Hay menos documentación que para Boot 3, pero la prueba valora criterio técnico actual.

## Decisión
Java 25 + Spring Boot 4.1.4, Maven Wrapper. Plan de contingencia (no necesario al final): bajar a 4.0.x. Sin Lombok ni MapStruct: records y mapeadores a mano. Sin H2 (ver ADR-0007).

## Consecuencias
* (+) Plataforma soportada a largo plazo; `ProblemDetail`, validación de métodos y cliente de pruebas modernos.
* (−) Algunas librerías aún publican versiones para Boot 3; se verificó cada dependencia (springdoc 3.x, Testcontainers 2.x, ArchUnit 1.5).
* La imagen Docker usa `eclipse-temurin:25` (JDK para compilar, JRE para ejecutar).
