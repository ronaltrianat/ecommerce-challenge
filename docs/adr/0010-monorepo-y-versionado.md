# ADR-0010: Monorepo, trunk-based y versionado semántico

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Backend, frontend, infraestructura y documentación evolucionan juntos y se entregan como un solo enlace.

## Decisión
Un repositorio con `backend/`, `frontend/`, `docs/`, `.github/`. Flujo ligero basado en `main`: ramas cortas (`feat/`, `fix/`, `docs/`, `chore/`, `ci/`), un cambio por PR. **Conventional Commits** (`feat(orders): …`) para que el historial sea legible y el CHANGELOG derivable. **SemVer** con tags anotados (`v0.1.0` … `v1.0.0`); un tag dispara el `release.yml` que publica las imágenes. `CHANGELOG.md` en formato Keep a Changelog.

## Consecuencias
* (+) Un clon reproduce todo. El historial cuenta el orden en que se construyó (esqueleto → auth → módulos → calidad → entrega).
* (−) Los pipelines de backend y frontend comparten repositorio; con filtros por ruta se podrían separar si el equipo crece.
