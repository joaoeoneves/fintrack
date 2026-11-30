// Who can touch what: every collection is the signed-in owner's alone; nothing else is readable or writable.
import { after, afterEach, before, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, doc, getDoc, setDoc } from 'firebase/firestore';
import { OTHER, OWNER, dbAs, seed, setupEnv, valid } from './helpers.js';

// Each writable collection with a valid document for it.
const writable = [
  ['expenses/e1', valid.expense],
  ['income/i1', valid.income],
  ['plannedIncome/p1', valid.plannedIncome],
  ['categories/FOOD', valid.builtInCategory],
  ['plan/salaryProfile', valid.salaryProfile],
  ['plan/automation', valid.automation],
  ['monthSettings/2026-11', valid.monthSettings],
  ['categoryGroups/g1', valid.categoryGroup],
  ['recurring/r1', valid.recurring],
  ['settings/preferences', valid.preferences],
  ['settings/suggestions', valid.suggestions],
];

let env;
before(async () => { env = await setupEnv(); });
afterEach(async () => { await env.clearFirestore(); });
after(async () => { await env.cleanup(); });

describe('owner', () => {
  for (const [sub, make] of writable) {
    it(`reads, writes and deletes users/{uid}/${sub}`, async () => {
      const db = dbAs(env, OWNER);
      const ref = doc(db, `users/${OWNER}/${sub}`);
      await assertSucceeds(setDoc(ref, make()));
      await assertSucceeds(getDoc(ref));
      await assertSucceeds(deleteDoc(ref));
    });
  }
});

describe('another signed-in user', () => {
  for (const [sub, make] of writable) {
    it(`cannot read, write or delete someone else's ${sub}`, async () => {
      await seed(env, `users/${OWNER}/${sub}`, make());
      const ref = doc(dbAs(env, OTHER), `users/${OWNER}/${sub}`);
      await assertFails(getDoc(ref));
      await assertFails(setDoc(ref, make()));
      await assertFails(deleteDoc(ref));
    });
  }
});

describe('signed out', () => {
  for (const [sub, make] of writable) {
    it(`cannot read or write ${sub}`, async () => {
      await seed(env, `users/${OWNER}/${sub}`, make());
      const ref = doc(dbAs(env, null), `users/${OWNER}/${sub}`);
      await assertFails(getDoc(ref));
      await assertFails(setDoc(ref, make()));
    });
  }
});

describe('paths outside the rules', () => {
  it('the user document itself is closed', async () => {
    const ref = doc(dbAs(env, OWNER), `users/${OWNER}`);
    await assertFails(setDoc(ref, { any: 1 }));
    await assertFails(getDoc(ref));
  });

  it('an unknown collection under the user is closed', async () => {
    await assertFails(setDoc(doc(dbAs(env, OWNER), `users/${OWNER}/secrets/x`), { any: 1 }));
  });

  it('an unknown document under plan or settings is closed', async () => {
    const db = dbAs(env, OWNER);
    await assertFails(setDoc(doc(db, `users/${OWNER}/plan/other`), { inputMode: 'NET' }));
    await assertFails(setDoc(doc(db, `users/${OWNER}/settings/other`), { theme: 'DARK' }));
  });

  it('a top-level collection is closed', async () => {
    await assertFails(setDoc(doc(dbAs(env, OWNER), 'public/x'), { any: 1 }));
  });
});

describe('legacy collections (budgets, goals)', () => {
  for (const sub of ['budgets/FOOD', 'goals/g1']) {
    it(`${sub}: the owner can read and delete but not create`, async () => {
      await seed(env, `users/${OWNER}/${sub}`, { amountCents: 100 });
      const ref = doc(dbAs(env, OWNER), `users/${OWNER}/${sub}`);
      await assertSucceeds(getDoc(ref));
      await assertFails(setDoc(ref, { amountCents: 200 }));
      await assertSucceeds(deleteDoc(ref));
    });
  }
});
