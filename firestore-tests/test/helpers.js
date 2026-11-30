// Shared setup for the firestore.rules tests: one emulator-backed test environment per file, cleared between tests.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Timestamp } from 'firebase/firestore';

const rulesPath = process.env.RULES_FILE ?? fileURLToPath(new URL('../../firestore.rules', import.meta.url));

export const OWNER = 'alice';
export const OTHER = 'mallory';

export async function setupEnv() {
  return initializeTestEnvironment({
    projectId: 'demo-fintrack',
    firestore: { rules: readFileSync(rulesPath, 'utf8') },
  });
}

/** Firestore as [uid] (signed in) or, with no uid, as a signed-out client. */
export function dbAs(env, uid) {
  return uid ? env.authenticatedContext(uid).firestore() : env.unauthenticatedContext().firestore();
}

/** Writes [data] at [path] bypassing the rules (test fixtures). */
export async function seed(env, path, data) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const { doc, setDoc } = await import('firebase/firestore');
    await setDoc(doc(ctx.firestore(), path), data);
  });
}

export const now = () => Timestamp.fromDate(new Date('2026-11-30T12:00:00Z'));

// Minimal valid documents, as the app writes them.
export const valid = {
  expense: () => ({ name: 'Groceries', amountCents: 1250, category: 'FOOD', date: now() }),
  income: () => ({ source: 'Salary', amountCents: 132660, date: now() }),
  plannedIncome: () => ({ label: 'Salary', amountCents: 132660, order: 0 }),
  builtInCategory: () => ({ iconKey: 'restaurant', colorKey: 'orange', kind: 'SPENDING', order: 0, archived: false, builtIn: true }),
  userCategory: () => ({
    name: 'Pets', iconKey: 'pets', colorKey: 'teal', kind: 'SPENDING', order: 5, archived: false, builtIn: false,
  }),
  salaryProfile: () => ({ inputMode: 'NET', netMonthlyCents: 132660 }),
  automation: () => ({ lineThrough: { sal: '2026-11' } }),
  monthSettings: () => ({ vacationDays: 2, otherDays: 1 }),
  categoryGroup: () => ({ name: 'Essentials', order: 0 }),
  recurring: () => ({
    type: 'EXPENSE', name: 'Rent', amountCents: 50000, category: 'RECURRING', frequency: 'MONTHLY', dayOfMonth: 1,
    startDate: '2026-01-01', active: true,
  }),
  preferences: () => ({ theme: 'DARK', language: 'PORTUGUESE' }),
  suggestions: () => ({ dismissedRecurring: ['gym'] }),
};
