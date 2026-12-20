import { defineConfig } from 'orval';

/** ORVAL_OUT lets `npm run api:check` generate into a scratch folder and compare it with the committed one. */
const out = process.env['ORVAL_OUT'] ?? 'src/app/api/generated';

/**
 * API client generated from the backend contract. Paths in the OpenAPI document already include the
 * `/api/v1` prefix, so requests are relative to the origin (`ng serve` proxies /api, nginx does in Docker).
 */
export default defineConfig({
  ecommerce: {
    input: {
      target: '../docs/openapi.yaml',
      override: { transformer: './tools/orval/openapi-transformer.mjs' },
    },
    output: {
      mode: 'tags-split',
      client: 'angular',
      target: `${out}/endpoints`,
      schemas: `${out}/models`,
      clean: true,
    },
  },
});
