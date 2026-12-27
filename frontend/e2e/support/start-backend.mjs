/**
 * Cross-platform launcher used by Playwright's `webServer` to start the Spring Boot backend
 * with the `local` profile (H2), the stub flight provider and a fast alert scheduler.
 *
 * Environment variables (FLIGHT_PROVIDER_TYPE, ALERT_SCHEDULER_ENABLED, ALERT_SCHEDULER_CRON,
 * SPRING_PROFILES_ACTIVE, ...) are provided by `playwright.config.ts` and inherited as-is.
 */
import { spawn } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const scriptDir = path.dirname(fileURLToPath(import.meta.url));
const backendDir = path.resolve(scriptDir, '../../../backend');
const isWindows = process.platform === 'win32';

const child = isWindows
  ? spawn('mvnw.cmd -q spring-boot:run', {
      cwd: backendDir,
      stdio: 'inherit',
      env: process.env,
      shell: true,
    })
  : spawn('./mvnw', ['-q', 'spring-boot:run'], {
      cwd: backendDir,
      stdio: 'inherit',
      env: process.env,
    });

let stopping = false;

function stop(signal) {
  if (stopping) {
    return;
  }
  stopping = true;
  if (!child.pid) {
    process.exit(0);
  }
  if (isWindows) {
    spawn('taskkill', ['/pid', String(child.pid), '/T', '/F'], { stdio: 'ignore' }).on(
      'exit',
      () => process.exit(0),
    );
    return;
  }
  child.kill(signal ?? 'SIGTERM');
  setTimeout(() => {
    try {
      child.kill('SIGKILL');
    } catch {
      // Process already exited.
    }
    process.exit(0);
  }, 5000).unref();
}

process.on('SIGTERM', () => stop('SIGTERM'));
process.on('SIGINT', () => stop('SIGINT'));

child.on('error', (error) => {
  console.error(`Unable to start TripMint backend from ${backendDir}:`, error);
  process.exit(1);
});

child.on('exit', (code, signal) => {
  if (signal) {
    process.exit(1);
  }
  process.exit(code ?? 0);
});
