# ADR-0002: Java 25 y Spring Boot 4.1

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Se necesita una plataforma con soporte a largo plazo para un servicio que debería poder mantenerse años. Spring Boot 4.1 trae Spring Framework 7, Hibernate 7, Spring Security 7 y Jackson 3 (paquete `tools.jackson`) y soporta oficialmente Java 25. Hay menos documentación que para Boot 3, pero es la línea vigente.

## Decisión
**Java 25 (LTS)** con **Spring Boot 4.1.4** y Maven Wrapper. Criterios: (1) es LTS, con actualizaciones de seguridad de varios proveedores y de la imagen `eclipse-temurin`; (2) Boot 4.1 lo soporta oficialmente, así que no se usa una combinación en el borde; (3) permite usar `record` para DTOs y comandos, y `RandomGenerator` para el pedido aleatorio inyectable y determinista en pruebas; (4) los *virtual threads* están disponibles aunque no se habilitaron: no se midió ninguna necesidad y el trabajo de una orden está dominado por la base de datos. Sin Lombok ni MapStruct (ADR-0012) y sin H2 (ADR-0007).

## Consecuencias
* (+) Plataforma soportada a largo plazo; `ProblemDetail`, validación de métodos y cliente de pruebas modernos.
* (−) Algunas librerías aún publican versiones para Boot 3; se verificó cada dependencia (springdoc 3.x, Testcontainers 2.x, ArchUnit 1.5).
* La imagen Docker usa `eclipse-temurin:25` (JDK para compilar, JRE para ejecutar).
