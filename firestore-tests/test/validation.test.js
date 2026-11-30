// What the owner may write: every document is checked for shape, types and ranges, so a modified client cannot
// store a negative amount, an unknown category, an out-of-range month or an unexpected field.
import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { doc, setDoc, writeBatch } from 'firebase/firestore';
import { OWNER, dbAs, now, seed, setupEnv, valid } from './helpers.js';

let env;
before(async () => { env = await setupEnv(); });
afterEach(async () => { await env.clearFirestore(); });
after(async () => { await env.cleanup(); });

const write = (sub, data) => setDoc(doc(dbAs(env, OWNER), `users/${OWNER}/${sub}`), data);
const ok = (sub, data) => assertSucceeds(write(sub, data));
const bad = (sub, data) => assertFails(write(sub, data));

describe('expenses', () => {
  const sub = 'expenses/e1';
  it('accepts a minimal expense and every optional field', async () => {
    await ok(sub, valid.expense());
    await ok(sub, {
      ...valid.expense(), note: 'n', isRefund: true, refundOf: 'e0', paidWithMealCard: true, needsReview: true,
      awaitingRefund: false, splitId: 's1', createdAt: now(), updatedAt: now(),
    });
  });
  it('rejects a zero, negative, fractional or huge amount', async () => {
    for (const amountCents of [0, -100, 12.5, 100000000001, '1250']) await bad(sub, { ...valid.expense(), amountCents });
  });
  it('rejects a missing or empty name and a missing date', async () => {
    const { name, date, ...rest } = valid.expense();
    await bad(sub, { ...rest, date });
    await bad(sub, { ...valid.expense(), name: '' });
    await bad(sub, { ...rest, name });
  });
  it('rejects a date that is not a timestamp', async () => {
    await bad(sub, { ...valid.expense(), date: '2026-11-30' });
  });
  it('rejects an unknown category, but accepts one of the user\'s own', async () => {
    await bad(sub, { ...valid.expense(), category: 'pets' });
    await bad(sub, { ...valid.expense(), category: 'bad id!' });
    await seed(env, `users/${OWNER}/categories/pets`, valid.userCategory());
    await ok(sub, { ...valid.expense(), category: 'pets' });
  });
  it('accepts a category created in the same batch', async () => {
    const db = dbAs(env, OWNER);
    const batch = writeBatch(db);
    batch.set(doc(db, `users/${OWNER}/categories/pets`), valid.userCategory());
    batch.set(doc(db, `users/${OWNER}/expenses/e1`), { ...valid.expense(), category: 'pets' });
    await assertSucceeds(batch.commit());
  });
  it('rejects a refundOf on an expense that is not a refund', async () => {
    await bad(sub, { ...valid.expense(), refundOf: 'e0' });
    await bad(sub, { ...valid.expense(), refundOf: 'e0', isRefund: false });
  });
  it('rejects a note over 2000 characters and an unexpected field', async () => {
    await bad(sub, { ...valid.expense(), note: 'x'.repeat(2001) });
    await ok(sub, { ...valid.expense(), note: 'x'.repeat(2000) });
    await bad(sub, { ...valid.expense(), owner: 'mallory' });
  });
});

describe('income', () => {
  const sub = 'income/i1';
  it('accepts a minimal income and a note and review flag', async () => {
    await ok(sub, valid.income());
    await ok(sub, { ...valid.income(), note: 'early', needsReview: true });
  });
  it('rejects a zero amount, an empty source and an unexpected field', async () => {
    await bad(sub, { ...valid.income(), amountCents: 0 });
    await bad(sub, { ...valid.income(), source: '' });
    await bad(sub, { ...valid.income(), category: 'FOOD' });
  });
});

describe('planned income lines', () => {
  const sub = 'plannedIncome/p1';
  it('accepts a zero amount (a line stopped by a version)', async () => {
    await ok(sub, { ...valid.plannedIncome(), amountCents: 0 });
    await bad(sub, { ...valid.plannedIncome(), amountCents: -1 });
  });
  it('checks the frequency and its month fields', async () => {
    await ok(sub, { ...valid.plannedIncome(), frequency: 'MONTHLY' });
    await bad(sub, { ...valid.plannedIncome(), frequency: 'MONTHLY', monthOfYear: 6 });
    await ok(sub, { ...valid.plannedIncome(), frequency: 'YEARLY', monthOfYear: 12 });
    await bad(sub, { ...valid.plannedIncome(), frequency: 'YEARLY' });
    await bad(sub, { ...valid.plannedIncome(), frequency: 'YEARLY', monthOfYear: 13 });
    await ok(sub, { ...valid.plannedIncome(), frequency: 'ONCE', yearMonth: '2026-12' });
    await bad(sub, { ...valid.plannedIncome(), frequency: 'ONCE', yearMonth: '2026-13' });
    await bad(sub, { ...valid.plannedIncome(), frequency: 'WEEKLY' });
  });
  it('accepts the salary profile keys and rejects others', async () => {
    for (const managedKey of ['profile_net_salary', 'profile_meal', 'profile_christmas_202612', 'profile_extra_bonus_3']) {
      await ok(sub, { ...valid.plannedIncome(), managedKey });
    }
    for (const managedKey of ['salary', 'profile_extra_bonus_13', 'profile_holiday_202613']) {
      await bad(sub, { ...valid.plannedIncome(), managedKey });
    }
  });
  it('checks the pay day, start month and amount versions', async () => {
    await ok(sub, { ...valid.plannedIncome(), payDay: 31, autoRecord: true, payDayEarlierIfClosed: true });
    await bad(sub, { ...valid.plannedIncome(), payDay: 32 });
    await bad(sub, { ...valid.plannedIncome(), startMonth: '11/2026' });
    const versions = Array.from({ length: 12 }, (_, i) => ({ from: `2026-${String(i + 1).padStart(2, '0')}`, amountCents: 100 }));
    await ok(sub, { ...valid.plannedIncome(), startMonth: '2026-01', versions });
    await bad(sub, { ...valid.plannedIncome(), versions: [...versions, { from: '2027-01' }] });
    await bad(sub, { ...valid.plannedIncome(), versions: [{ from: '2026-01', amountCents: -1 }] });
    await bad(sub, { ...valid.plannedIncome(), versions: [{ from: '2026-01', extra: 1 }] });
    await bad(sub, { ...valid.plannedIncome(), versions: [{ amountCents: 100 }] });
    await bad(sub, { ...valid.plannedIncome(), versions: [{ from: 202601 }] });
    await bad(sub, { ...valid.plannedIncome(), versions: ['2026-01'] });
    await ok(sub, { ...valid.plannedIncome(), versions: [{ from: '2026-01', amountCents: null }, { from: '2026-02' }] });
  });
  it('fits the app\'s worst case (12 versions, every field) in the 1000-expression limit', async () => {
    const versions = Array.from({ length: 12 }, (_, i) => ({ from: `2026-${String(i + 1).padStart(2, '0')}`, amountCents: 100 }));
    await ok(sub, {
      ...valid.plannedIncome(), basis: 'PER_WORKING_DAY', frequency: 'YEARLY', monthOfYear: 12, skipMonths: [1, 2],
      managedKey: 'profile_extra_bonus_12', autoRecord: true, payDay: 31, payDayEarlierIfClosed: true,
      startMonth: '2026-01', versions, updatedAt: now(),
    });
  });
});

describe('categories', () => {
  it('a built-in override must keep builtIn true and may leave the name out', async () => {
    await ok('categories/FOOD', valid.builtInCategory());
    await bad('categories/FOOD', { ...valid.builtInCategory(), builtIn: false, name: 'Food' });
  });
  it('a user category needs a name and builtIn false', async () => {
    await ok('categories/pets', valid.userCategory());
    const { name, ...noName } = valid.userCategory();
    await bad('categories/pets', noName);
    await bad('categories/pets', { ...valid.userCategory(), builtIn: true });
  });
  it('checks the keys, kind and id shape', async () => {
    await bad('categories/pets', { ...valid.userCategory(), iconKey: 'Pets Icon' });
    await bad('categories/pets', { ...valid.userCategory(), kind: 'INCOME' });
    await bad('categories/bad id', valid.userCategory());
    await ok('categories/pets', { ...valid.userCategory(), groupId: 'g1', mealCardByDefault: true });
  });
});

describe('salary profile', () => {
  const sub = 'plan/salaryProfile';
  it('needs a known input mode', async () => {
    await ok(sub, valid.salaryProfile());
    await ok(sub, { inputMode: 'GROSS', baseGrossCents: 200000, ssPpm: 110000, irsBasePpm: 150000 });
    await bad(sub, { inputMode: 'HOURLY' });
    await bad(sub, {});
  });
  it('checks rates, months and enums', async () => {
    await bad(sub, { ...valid.salaryProfile(), ssPpm: 1000001 });
    await bad(sub, { ...valid.salaryProfile(), subsidySpreadPpm: 250000 });
    await bad(sub, { ...valid.salaryProfile(), christmasSubsidyMonth: 0 });
    await bad(sub, { ...valid.salaryProfile(), vacationDaysPerYear: 61 });
    await bad(sub, { ...valid.salaryProfile(), sector: 'MILITARY' });
    await ok(sub, { ...valid.salaryProfile(), sector: 'PUBLIC', mealPayment: 'CARD', raiseInFebruary: true });
  });
  it('caps extras at 10 and checks each one\'s fields (values are validated by the app on read)', async () => {
    const extra = { id: 'bonus', name: 'Bonus', amountType: 'FIXED_CENTS', amount: 50000, months: [3] };
    await ok(sub, { ...valid.salaryProfile(), extras: [extra] });
    await bad(sub, { ...valid.salaryProfile(), extras: [{ ...extra, owner: 'mallory' }] });
    await bad(sub, { ...valid.salaryProfile(), extras: ['bonus'] });
    await bad(sub, { ...valid.salaryProfile(), extras: { bonus: extra } });
    await bad(sub, { ...valid.salaryProfile(), extras: Array.from({ length: 11 }, (_, i) => ({ ...extra, id: `b${i}` })) });
  });
  it('fits the worst case (10 extras and every field) in the 1000-expression limit', async () => {
    const extras = Array.from({ length: 10 }, (_, i) => ({
      id: `b${i}`, name: `Bonus ${i}`, amountType: 'PERCENT_OF_ANNUAL_GROSS_PPM', amount: 1000000,
      months: [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12], deductions: 'IRS_SS', feePpm: 1000000, amountScope: 'PER_PAYMENT',
    }));
    await ok(sub, {
      inputMode: 'GROSS', baseGrossCents: 200000, subsidySpreadPpm: 500000, irsBasePpm: 150000, irsSubsidiesPpm: 150000,
      ssPpm: 110000, irsJovemExemptPpm: 500000, netMonthlyCents: 132660, netHolidayLumpCents: 100000,
      netChristmasLumpCents: 100000, mealRatePerDayCents: 1046, vacationDaysPerYear: 27, mealSkipMonths: [8],
      holidaySubsidyMonth: 7, christmasSubsidyMonth: 11, extras, sector: 'PRIVATE', mealPayment: 'CARD',
      otherDeductionsPpm: 0, raiseInFebruary: true, updatedAt: now(),
    });
  });
});

describe('automation and month settings', () => {
  it('automation keeps to its fields', async () => {
    await ok('plan/automation', valid.automation());
    await bad('plan/automation', { ...valid.automation(), salaryPaysNextMonth: 'yes' });
    await bad('plan/automation', { ...valid.automation(), other: 1 });
  });
  it('month settings need a yyyy-MM id and at most 23 days off in total', async () => {
    await ok('monthSettings/2026-11', valid.monthSettings());
    await bad('monthSettings/november', valid.monthSettings());
    await ok('monthSettings/2026-11', { vacationDays: 20, otherDays: 3 });
    await bad('monthSettings/2026-11', { vacationDays: 20, otherDays: 4 });
    await bad('monthSettings/2026-11', { vacationDays: -1 });
  });
});

describe('category groups', () => {
  it('need a name and an order', async () => {
    await ok('categoryGroups/g1', valid.categoryGroup());
    await bad('categoryGroups/g1', { name: '', order: 0 });
    await bad('categoryGroups/g1', { name: 'Essentials' });
    await bad('categoryGroups/bad id', valid.categoryGroup());
  });
});

describe('recurring items', () => {
  const sub = 'recurring/r1';
  it('accepts a monthly and a yearly expense', async () => {
    await ok(sub, valid.recurring());
    await ok(sub, { ...valid.recurring(), frequency: 'YEARLY', monthOfYear: 3, endDate: '2027-03-01', autoPost: true });
  });
  it('rejects income, a yearly item without a month and a bad day or date', async () => {
    await bad(sub, { ...valid.recurring(), type: 'INCOME' });
    await bad(sub, { ...valid.recurring(), frequency: 'YEARLY' });
    await bad(sub, { ...valid.recurring(), dayOfMonth: 0 });
    await bad(sub, { ...valid.recurring(), startDate: '01/01/2026' });
    await bad(sub, { ...valid.recurring(), category: 'nope' });
  });
});

describe('settings', () => {
  it('preferences take known values only', async () => {
    await ok('settings/preferences', valid.preferences());
    await bad('settings/preferences', { theme: 'BLUE' });
    await bad('settings/preferences', { language: 'SPANISH' });
  });
  it('dismissed suggestions are capped at 500', async () => {
    await ok('settings/suggestions', { dismissedRecurring: Array(500).fill('x') });
    await bad('settings/suggestions', { dismissedRecurring: Array(501).fill('x') });
  });
});
