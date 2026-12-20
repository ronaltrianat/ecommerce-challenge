## What and why
<!-- The problem this solves, not a list of files. Link the ADR if it changes a decision. -->

## How to verify
<!-- Commands or steps. -->

## Checklist
- [ ] Title follows Conventional Commits (`feat(orders): ...`)
- [ ] Tests added or updated; `./mvnw verify` / `npm test` pass locally
- [ ] `docs/openapi.yaml` regenerated if the API changed (`-Dopenapi.update=true`) and the frontend client too (`npm run api:generate`)
- [ ] Flyway migration added (never edit an applied one) if the schema changed
- [ ] ADR or docs updated if a decision changed
