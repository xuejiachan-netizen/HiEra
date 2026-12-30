import { createRequire } from 'node:module';
import { readFileSync } from 'node:fs';

const require = createRequire(import.meta.url);
const sim = require('./sim.js');

const code = readFileSync('harness.js', 'utf8');
const result = await sim.runAll(sim.compileHarness(code));
console.log('passed:', result.passed, 'score:', result.score);
console.log('parts:', result.parts);
console.log('stats:', result.stats);
console.log('byScenario:', result.byScenario);
if (!result.passed) process.exitCode = 1;
