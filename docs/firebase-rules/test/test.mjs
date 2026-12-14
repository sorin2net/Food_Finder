// Teste pentru regulile din ../rules-1.5.json, rulate pe emulatorul local Firebase (nu pe baza reală).
// Pornire: npm test (cere Java 21 sau mai nou pentru emulator).
import fs from "node:fs";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { ref, update, set, get, remove, query, orderByChild, limitToLast, endAt, serverTimestamp } from "firebase/database";

const env = await initializeTestEnvironment({
  projectId: "demo-shaorma",
  database: { host: "127.0.0.1", port: 9000, rules: fs.readFileSync(new URL("../rules-1.5.json", import.meta.url), "utf8") },
});

const TS = serverTimestamp();
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).database();
const root = (uid) => ref(db(uid));
const admin = async (fn) => { let out; await env.withSecurityRulesDisabled(async (ctx) => { out = await fn(ctx.database()); }); return out; };
const read = (path) => admin(async (d) => (await get(ref(d, path))).val());

let passed = 0, failed = 0;
async function t(name, fn) {
  try { await fn(); passed++; console.log("  ok   " + name); }
  catch (e) { failed++; console.log("  FAIL " + name + "\n       " + (e.message || e)); }
}

const profiles = {
  alice: { name: "Alice", xp: 120, photoUrl: "https://example.com/a.png" },
  bob: { name: "Bob", xp: 40 },
  eve: { name: "Eve", xp: 10 },
  boss: { name: "Boss", xp: 5 },
};

async function seed() {
  await env.clearDatabase();
  await admin(async (d) => {
    await set(ref(d, "StoresByCity/iasi/s1"), { Title: "Local 1" });
    for (const [uid, p] of Object.entries(profiles)) await set(ref(d, `users/${uid}`), { ...p, updatedAt: Date.now() });
    await set(ref(d, "admins/boss"), true);
    await set(ref(d, "banned/eve"), true);
  });
}

/** Media după ce recenzia lui uid devine newStars (null = ștearsă), calculată din ce e acum în bază. */
async function statsAfter(uid, newStars, store = "iasi/s1") {
  const s = (await read(`reviewStats/${store}`)) || { count: 0, sum: 0 };
  const old = await read(`reviews/${store}/${uid}`);
  return {
    count: s.count + (newStars != null ? 1 : 0) - (old ? 1 : 0),
    sum: s.sum + (newStars ?? 0) - (old ? old.stars : 0),
  };
}

/**
 * Ce trimite aplicația la scrierea unei recenzii, într-o singură operație:
 * recenzia, indexul, limita de timp și media actualizată.
 */
async function reviewWrite(uid, over = {}, { store = "iasi/s1", index = true, rate = true, stats = "auto" } = {}) {
  const p = profiles[uid];
  const review = { stars: 4, text: "Bună", createdAt: TS, updatedAt: TS, name: p.name, xp: p.xp, ...over };
  if (p.photoUrl && !("photoUrl" in over)) review.photoUrl = p.photoUrl;
  const m = { [`reviews/${store}/${uid}`]: review };
  if (index) m[`userReviews/${uid}/${store}`] = true;
  if (rate) m[`rateLimits/${uid}`] = TS;
  if (stats === "auto") m[`reviewStats/${store}`] = await statsAfter(uid, review.stars, store);
  else if (stats) m[`reviewStats/${store}`] = stats;
  return m;
}
async function reviewDelete(uid, store = "iasi/s1", withStats = true, index = true) {
  const m = { [`reviews/${store}/${uid}`]: null };
  if (index) m[`userReviews/${uid}/${store}`] = null;
  if (withStats) m[`reviewStats/${store}`] = await statsAfter(uid, null, store);
  return m;
}
function replyWrite(uid, reviewUid, id, over = {}) {
  return {
    [`replies/iasi/s1/${reviewUid}/${id}`]: { uid, name: profiles[uid].name, text: "Răspuns", createdAt: TS, ...over },
    [`userReplies/${uid}/iasi/s1/${reviewUid}/${id}`]: true,
    [`rateLimits/${uid}`]: TS,
  };
}
/** Simulează că au trecut peste 10 secunde de la ultima scriere a utilizatorului. */
const cool = (uid) => admin((d) => set(ref(d, `rateLimits/${uid}`), Date.now() - 20000));

console.log("Recenzii");
await seed();
await t("fără cont nu poți scrie", async () => assertFails(update(root(null), await reviewWrite("alice"))));
await t("Alice scrie o recenzie", async () => assertSucceeds(update(root("alice"), await reviewWrite("alice"))));
await t("media e 1 recenzie, 4 stele", async () => { const s = await read("reviewStats/iasi/s1"); if (s.count !== 1 || s.sum !== 4) throw new Error(JSON.stringify(s)); });
await cool("alice");
await t("6 stele refuzat", async () => assertFails(update(root("alice"), await reviewWrite("alice", { stars: 6 }))));
await t("2.5 stele refuzat", async () => assertFails(update(root("alice"), await reviewWrite("alice", { stars: 2.5 }))));
await t("text de 501 caractere refuzat", async () => assertFails(update(root("alice"), await reviewWrite("alice", { text: "x".repeat(501) }))));
await t("nume diferit de profil refuzat", async () => assertFails(update(root("alice"), await reviewWrite("alice", { name: "Altcineva" }))));
await t("XP diferit de profil refuzat", async () => assertFails(update(root("alice"), await reviewWrite("alice", { xp: 9999 }))));
await t("poză diferită de profil refuzată", async () => assertFails(update(root("alice"), await reviewWrite("alice", { photoUrl: "https://evil.com/x.png" }))));
await t("câmp în plus refuzat", async () => assertFails(update(root("alice"), await reviewWrite("alice", { extra: 1 }))));
await t("local inexistent refuzat", async () => assertFails(update(root("bob"), await reviewWrite("bob", {}, { store: "iasi/nu-exista" }))));
await t("fără indexul userReviews refuzat", async () => assertFails(update(root("bob"), await reviewWrite("bob", {}, { index: false }))));
await t("fără limita de timp refuzat", async () => assertFails(update(root("bob"), await reviewWrite("bob", {}, { rate: false }))));
await t("Bob nu poate scrie recenzia Alicei", async () => assertFails(update(root("bob"), { ...(await reviewWrite("alice")), [`rateLimits/bob`]: TS })));

const created = await read("reviews/iasi/s1/alice/createdAt");
await t("a doua scriere sub 10 secunde refuzată", async () => {
  await admin((d) => set(ref(d, "rateLimits/alice"), Date.now()));
  await assertFails(update(root("alice"), await reviewWrite("alice", { stars: 5, createdAt: created })));
});
await cool("alice");
await t("editare 4 -> 5 stele cu aceeași dată de creare", async () => assertSucceeds(update(root("alice"), await reviewWrite("alice", { stars: 5, createdAt: created }))));
await t("după editare: tot 1 recenzie, suma 5", async () => { const s = await read("reviewStats/iasi/s1"); if (s.count !== 1 || s.sum !== 5) throw new Error(JSON.stringify(s)); });
await cool("alice");
await t("schimbarea datei de creare refuzată", async () => assertFails(update(root("alice"), await reviewWrite("alice", { createdAt: 1000 }))));

await t("Eve (blocată) nu poate scrie", async () => assertFails(update(root("eve"), await reviewWrite("eve"))));
await admin((d) => update(ref(d), {
  "reviews/iasi/s1/eve": { stars: 1, text: "", createdAt: 1, updatedAt: 1, name: "Eve", xp: 10 },
  "userReviews/eve/iasi/s1": true,
  "reviewStats/iasi/s1": { count: 2, sum: 6 },
}));
await t("Eve (blocată) își poate șterge recenzia", async () => assertSucceeds(update(root("eve"), await reviewDelete("eve"))));
await t("după ștergere: 1 recenzie, suma 5", async () => { const s = await read("reviewStats/iasi/s1"); if (s.count !== 1 || s.sum !== 5) throw new Error(JSON.stringify(s)); });

console.log("Media (reviewStats)");
await t("recenzie fără actualizarea mediei refuzată", async () => assertFails(update(root("bob"), await reviewWrite("bob", {}, { stats: null }))));
await t("medie umflată (+2 recenzii) refuzată", async () => assertFails(update(root("bob"), await reviewWrite("bob", {}, { stats: { count: 3, sum: 9 } }))));
await t("suma greșită refuzată", async () => assertFails(update(root("bob"), await reviewWrite("bob", { stars: 1 }, { stats: { count: 2, sum: 10 } }))));
await t("media scrisă singură, fără recenzie, refuzată", () => assertFails(set(ref(db("bob"), "reviewStats/iasi/s1"), { count: 50, sum: 250 })));
await t("ștergerea mediei refuzată", () => assertFails(remove(ref(db("bob"), "reviewStats/iasi/s1"))));
await t("ștergerea recenziei fără scăderea mediei refuzată", async () => assertFails(update(root("alice"), await reviewDelete("alice", "iasi/s1", false))));
await t("doi deodată: al doilea, cu media veche, e refuzat", async () => {
  await cool("bob"); await cool("eve");
  const bobWrite = await reviewWrite("bob", { stars: 3 });
  await admin((d) => set(ref(d, "banned/eve"), null));
  await assertSucceeds(update(root("eve"), await reviewWrite("eve", { stars: 2 })));
  await assertFails(update(root("bob"), bobWrite));
  // Aplicația reîncearcă: citește media nouă și trimite din nou.
  await assertSucceeds(update(root("bob"), await reviewWrite("bob", { stars: 3 })));
});
await t("media finală: 3 recenzii, suma 10", async () => { const s = await read("reviewStats/iasi/s1"); if (s.count !== 3 || s.sum !== 10) throw new Error(JSON.stringify(s)); });
await t("oricine citește media", () => assertSucceeds(get(ref(db(null), "reviewStats/iasi/s1"))));
await admin((d) => set(ref(d, "banned/eve"), true));

console.log("Citire pe pagini de câte 10");
await admin(async (d) => {
  const m = {};
  for (let i = 1; i <= 25; i++) {
    m[`users/u${i}`] = { name: `U${i}`, xp: 0, updatedAt: 1 };
    m[`reviews/iasi/s1/u${i}`] = { stars: 3, text: `r${i}`, createdAt: i, updatedAt: i, name: `U${i}`, xp: 0 };
  }
  await update(ref(d), m);
});
const page = async (cursor) => {
  let q = query(ref(db(null), "reviews/iasi/s1"), orderByChild("updatedAt"));
  if (cursor) q = query(q, endAt(cursor.updatedAt, cursor.key));
  const snap = await get(query(q, limitToLast(cursor ? 11 : 10)));
  const rows = [];
  snap.forEach((c) => { rows.push({ key: c.key, updatedAt: c.val().updatedAt }); });
  return rows.reverse().filter((r) => !cursor || r.key !== cursor.key);
};
await t("prima pagină: cele mai noi 10", async () => {
  const p1 = await page(null);
  if (p1.length !== 10) throw new Error(`am primit ${p1.length}`);
});
await t("pagina a doua continuă exact după prima, fără dubluri", async () => {
  const p1 = await page(null);
  const p2 = await page(p1[p1.length - 1]);
  const keys = new Set([...p1, ...p2].map((r) => r.key));
  if (p2.length !== 10 || keys.size !== 20) throw new Error(`p2=${p2.length}, distincte=${keys.size}`);
  if (p2[0].updatedAt > p1[p1.length - 1].updatedAt) throw new Error("ordinea nu e descrescătoare");
});
await t("citirea a 100 deodată refuzată", () => assertFails(get(query(ref(db(null), "reviews/iasi/s1"), orderByChild("updatedAt"), limitToLast(100)))));
await t("citirea fără limită refuzată", () => assertFails(get(ref(db(null), "reviews/iasi/s1"))));
await t("recenzia proprie se citește direct", () => assertSucceeds(get(ref(db("alice"), "reviews/iasi/s1/alice"))));
await t("indexul altcuiva nu se citește", () => assertFails(get(ref(db("bob"), "userReviews/alice"))));
await t("clasamentul din 1.4 merge la fel", () => assertSucceeds(get(query(ref(db(null), "users"), orderByChild("xp"), limitToLast(50)))));

console.log("Răspunsuri");
await cool("bob");
await t("Bob răspunde la recenzia Alicei", () => assertSucceeds(update(root("bob"), replyWrite("bob", "alice", "r1"))));
await cool("bob");
await t("Bob răspunde din nou (mai multe răspunsuri, fără limită de număr)", () => assertSucceeds(update(root("bob"), replyWrite("bob", "alice", "r1b"))));
await cool("alice");
await t("Alice răspunde sub propria recenzie", () => assertSucceeds(update(root("alice"), replyWrite("alice", "alice", "r1c"))));
await cool("bob");
await t("răspuns în numele altcuiva refuzat", () => assertFails(update(root("bob"), { ...replyWrite("alice", "alice", "r2"), [`rateLimits/bob`]: TS })));
await t("răspuns la o recenzie inexistentă refuzat", () => assertFails(update(root("bob"), replyWrite("bob", "nimeni", "r3"))));
await t("răspuns gol refuzat", () => assertFails(update(root("bob"), replyWrite("bob", "alice", "r4", { text: "" }))));
await t("răspuns de 301 caractere refuzat", () => assertFails(update(root("bob"), replyWrite("bob", "alice", "r5", { text: "x".repeat(301) }))));
await t("Alice nu poate modifica răspunsul lui Bob", async () => {
  await cool("alice");
  await assertFails(update(root("alice"), { "replies/iasi/s1/alice/r1/text": "schimbat", "rateLimits/alice": TS }));
});
await t("oricine citește răspunsurile unui local", () => assertSucceeds(get(ref(db(null), "replies/iasi/s1"))));
await t("Bob își șterge răspunsul", () => assertSucceeds(update(root("bob"), { "replies/iasi/s1/alice/r1": null, "userReplies/bob/iasi/s1/alice/r1": null })));
await t("autoarea recenziei șterge tot firul", () => assertSucceeds(remove(ref(db("alice"), "replies/iasi/s1/alice"))));

console.log("Raportare și admin");
const report = (uid, over = {}) => ({
  "reports/rep1": { city: "iasi", storeKey: "s1", reviewUid: "alice", reporterUid: uid, reason: "Limbaj urât", createdAt: TS, ...over },
  [`rateLimits/${uid}`]: TS,
});
await cool("bob");
await t("fără cont nu poți raporta", () => assertFails(update(root(null), report("bob"))));
await t("raport în numele altcuiva refuzat", () => assertFails(update(root("bob"), report("alice"))));
await t("Bob raportează recenzia", () => assertSucceeds(update(root("bob"), report("bob"))));
await t("Bob nu poate citi rapoartele", () => assertFails(get(ref(db("bob"), "reports"))));
await t("Bob nu poate șterge raportul", () => assertFails(remove(ref(db("bob"), "reports/rep1"))));
await t("adminul citește rapoartele", () => assertSucceeds(get(ref(db("boss"), "reports"))));
await t("adminul închide raportul", () => assertSucceeds(remove(ref(db("boss"), "reports/rep1"))));
await t("Bob nu poate ascunde recenzii", () => assertFails(set(ref(db("bob"), "hidden/iasi/s1/alice"), true)));
await t("adminul ascunde recenzia", () => assertSucceeds(set(ref(db("boss"), "hidden/iasi/s1/alice"), true)));
await t("oricine vede ce e ascuns", () => assertSucceeds(get(ref(db(null), "hidden/iasi/s1"))));
await t("Bob nu poate bloca pe nimeni", () => assertFails(set(ref(db("bob"), "banned/alice"), true)));
await t("adminul îl blochează pe Bob", () => assertSucceeds(set(ref(db("boss"), "banned/bob"), true)));
await cool("bob");
await t("Bob (blocat) nu poate răspunde", () => assertFails(update(root("bob"), replyWrite("bob", "alice", "r8"))));
await t("Bob (blocat) nu poate modifica recenzia", async () => assertFails(update(root("bob"), await reviewWrite("bob", { stars: 5 }))));
await t("Bob vede că e blocat", () => assertSucceeds(get(ref(db("bob"), "banned/bob"))));
await t("Alice nu vede cine e blocat", () => assertFails(get(ref(db("alice"), "banned/bob"))));
await t("nimeni nu se face singur admin", () => assertFails(set(ref(db("alice"), "admins/alice"), true)));
await t("adminul își vede rolul", () => assertSucceeds(get(ref(db("boss"), "admins/boss"))));

console.log("Ștergerea contului");
await cool("bob");
await admin((d) => set(ref(d, "banned/bob"), null));
await update(root("bob"), replyWrite("bob", "alice", "r7"));
await t("Bob își șterge tot (profil, recenzie, răspunsuri, indexuri, media)", async () => assertSucceeds(update(root("bob"), {
  ...(await reviewDelete("bob", "iasi/s1", true, false)),
  "users/bob": null, "replies/iasi/s1/alice/r7": null, "userReplies/bob": null, "userReviews/bob": null, "rateLimits/bob": null,
})));
await t("Alice își șterge tot (profil, recenzie, indexuri, media)", async () => assertSucceeds(update(root("alice"), {
  ...(await reviewDelete("alice", "iasi/s1", true, false)),
  "users/alice": null, "userReviews/alice": null, "rateLimits/alice": null,
})));
await t("media rămâne corectă: doar recenzia Evei și cele 25 puse de test nu intră", async () => {
  const s = await read("reviewStats/iasi/s1");
  if (s.count !== 1 || s.sum !== 2) throw new Error(JSON.stringify(s));
});

console.log(`\n${passed} trecute, ${failed} picate`);
await env.cleanup();
process.exit(failed ? 1 : 0);
