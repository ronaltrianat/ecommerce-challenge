/**
 * Fails when the committed generated API client is out of sync with docs/openapi.yaml.
 * Regenerates into a temporary folder (never touching the committed one) and compares both trees.
 */
import { execFileSync } from 'node:child_process';
import { mkdtempSync, readdirSync, readFileSync, rmSync, statSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, relative } from 'node:path';

const committed = 'src/app/api/generated';
const scratch = mkdtempSync(join(tmpdir(), 'orval-check-'));

function listFiles(root) {
  const files = [];
  const walk = (dir) => {
    for (const entry of readdirSync(dir)) {
      const full = join(dir, entry);
      if (statSync(full).isDirectory()) {
        walk(full);
      } else {
        files.push(relative(root, full));
      }
    }
  };
  walk(root);
  return files.sort();
}

try {
  execFileSync('npx', ['orval'], {
    stdio: ['ignore', 'ignore', 'inherit'],
    env: { ...process.env, ORVAL_OUT: scratch },
  });
  const fresh = new Map(listFiles(scratch).map((f) => [f, readFileSync(join(scratch, f), 'utf8')]));
  const current = new Map(
    listFiles(committed).map((f) => [f, readFileSync(join(committed, f), 'utf8')]),
  );
  const problems = [];
  for (const [file, content] of fresh) {
    if (!current.has(file)) problems.push(`missing: ${file}`);
    else if (current.get(file) !== content) problems.push(`differs: ${file}`);
  }
  for (const file of current.keys()) {
    if (!fresh.has(file)) problems.push(`stale: ${file}`);
  }
  if (problems.length > 0) {
    console.error(
      'The generated API client is out of date. Run "npm run api:generate".\n' +
        problems.join('\n'),
    );
    process.exitCode = 1;
  } else {
    console.log(`API client up to date (${fresh.size} files).`);
  }
} finally {
  rmSync(scratch, { recursive: true, force: true });
}
