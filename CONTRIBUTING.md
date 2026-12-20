# Contribuir

## Flujo
1. Rama corta desde `main`: `feat/…`, `fix/…`, `docs/…`, `chore/…`, `ci/…`.
2. Commits con [Conventional Commits](https://www.conventionalcommits.org/): `feat(orders): reject empty baskets`. Tipos: `feat fix docs test refactor build ci chore perf`. El título de la PR sigue la misma convención (lo comprueba CI).
3. Un cambio por PR, con pruebas. No se reescribe el historial publicado.
4. Versionado SemVer con tags anotados (`git tag -a v1.0.0 -m "..."`); el tag publica las imágenes. Anotar el cambio en `CHANGELOG.md` y alinear la versión de `backend/pom.xml` y `frontend/package.json` (`npm version X.Y.Z --no-git-tag-version`).

## Entorno
Java 25, Node 24 / npm 11 y Docker (Compose v2). En Windows, usa Git Bash o WSL para los comandos de bash (`./mvnw`, `export`, `cp`); en PowerShell: `.\mvnw.cmd`, `$env:JWT_SECRET="..."`, `copy`.

## Puerta de calidad local
```bash
cd backend && ./mvnw verify            # unitarias + integración (Docker) + ArchUnit + contrato + JaCoCo + Checkstyle + SpotBugs
cd frontend && npm ci && npm run lint && npm run format:check && npm test && npm run build
```
`JWT_SECRET` debe estar definido para las pruebas de integración (`export JWT_SECRET=local-test-only-0123456789abcdef0123`).

## Cuando cambia la API
```bash
cd backend && ./mvnw verify -Dit.test=OpenApiContractIT -Dopenapi.update=true -Dtest=NoSuchTest -Dsurefire.failIfNoSpecifiedTests=false
cd ../frontend && npm run api:generate
```
Revisar el diff de `docs/openapi.yaml`: es el contrato.

## Cuando cambia la base de datos
Añadir `V{n}__descripcion.sql` en `backend/src/main/resources/db/migration`. **Nunca editar una migración ya aplicada.** Regenerar `docs/db/schema.sql` (ver cabecera del archivo).

## Reglas de arquitectura (las impone `ArchitectureTest`)
Los módulos solo se llaman por su paquete `api`; `@Transactional` solo en `application`; el motor de descuentos no importa Spring, JPA ni `Clock`. Si una regla estorba, se discute en un ADR, no se desactiva el test.
