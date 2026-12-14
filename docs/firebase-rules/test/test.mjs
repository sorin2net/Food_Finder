// Teste pentru regulile din ../rules-1.5.json, rulate pe emulatorul local Firebase (nu pe baza reală).
// Pornire: npm test (cere Java pentru emulator).
import fs from "node:fs";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { ref, update, set, get, remove, query, orderByChild, limitToLast, serverTimestamp } from "firebase/database";

const env = await initializeTestEnvironment({
  projectId: "demo-shaorma",
  database: { host: "127.0.0.1", port: 9000, rules: fs.readFileSync(new URL("../rules-1.5.json", import.meta.url), "utf8") },
});

const TS = serverTimestamp();
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).database();
const admin = async (fn) => { let out; await env.withSecurityRulesDisabled(async (ctx) => { out = await fn(ctx.database()); }); return out; };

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
    await set(ref(d, "Stores/s1"), { Title: "Local 1" });
    for (const [uid, p] of Object.entries(profiles)) await set(ref(d, `users/${uid}`), { ...p, updatedAt: Date.now() });
    await set(ref(d, "admins/boss"), true);
    await set(ref(d, "banned/eve"), true);
  });
}

/** Ce trimite aplicația la scrierea unei recenzii: recenzia, indexul și limita de timp, într-o singură operație. */
function reviewWrite(uid, over = {}, { store = "s1", index = true, rate = true } = {}) {
  const p = profiles[uid];
  const review = { stars: 4, text: "Bună", createdAt: TS, updatedAt: TS, name: p.name, xp: p.xp, ...over };
  if (p.photoUrl && !("photoUrl" in over)) review.photoUrl = p.photoUrl;
  for (const k of Object.keys(review)) if (review[k] === undefined) delete review[k];
  const m = { [`reviews/${store}/${uid}`]: review };
  if (index) m[`userReviews/${uid}/${store}`] = true;
  if (rate) m[`rateLimits/${uid}`] = TS;
  return m;
}
function replyWrite(uid, reviewUid, id, over = {}) {
  return {
    [`replies/s1/${reviewUid}/${id}`]: { uid, name: profiles[uid].name, text: "Răspuns", createdAt: TS, ...over },
    [`userReplies/${uid}/s1/${reviewUid}/${id}`]: true,
    [`rateLimits/${uid}`]: TS,
  };
}
/** Simulează că au trecut peste 10 secunde de la ultima scriere a utilizatorului. */
const cool = (uid) => admin((d) => set(ref(d, `rateLimits/${uid}`), Date.now() - 20000));
const root = (uid) => ref(db(uid));

console.log("Recenzii");
await seed();
await t("fără cont nu poți scrie", () => assertFails(update(root(null), reviewWrite("alice"))));
await t("Alice scrie o recenzie", () => assertSucceeds(update(root("alice"), reviewWrite("alice"))));
await cool("alice");
await t("6 stele refuzat", () => assertFails(update(root("alice"), reviewWrite("alice", { stars: 6 }))));
await t("2.5 stele refuzat", () => assertFails(update(root("alice"), reviewWrite("alice", { stars: 2.5 }))));
await t("text de 501 caractere refuzat", () => assertFails(update(root("alice"), reviewWrite("alice", { text: "x".repeat(501) }))));
await t("nume diferit de profil refuzat", () => assertFails(update(root("alice"), reviewWrite("alice", { name: "Altcineva" }))));
await t("XP diferit de profil refuzat", () => assertFails(update(root("alice"), reviewWrite("alice", { xp: 9999 }))));
await t("poză diferită de profil refuzată", () => assertFails(update(root("alice"), reviewWrite("alice", { photoUrl: "https://evil.com/x.png" }))));
await t("câmp în plus refuzat", () => assertFails(update(root("alice"), reviewWrite("alice", { extra: 1 }))));
await t("local inexistent refuzat", () => assertFails(update(root("bob"), reviewWrite("bob", {}, { store: "nu-exista" }))));
await t("fără indexul userReviews refuzat", () => assertFails(update(root("bob"), reviewWrite("bob", {}, { index: false }))));
await t("fără limita de timp refuzat", () => assertFails(update(root("bob"), reviewWrite("bob", {}, { rate: false }))));
await t("Bob nu poate scrie recenzia Alicei", () => assertFails(update(root("bob"), { ...reviewWrite("alice"), [`rateLimits/bob`]: TS })));

const created = (await admin((d) => get(ref(d, "reviews/s1/alice/createdAt")))).val();
await t("a doua scriere sub 10 secunde refuzată", async () => {
  await admin((d) => set(ref(d, "rateLimits/alice"), Date.now()));
  await assertFails(update(root("alice"), reviewWrite("alice", { stars: 5, createdAt: created })));
});
await cool("alice");
await t("editare cu aceeași dată de creare permisă", () => assertSucceeds(update(root("alice"), reviewWrite("alice", { stars: 5, createdAt: created }))));
await cool("alice");
await t("schimbarea datei de creare refuzată", () => assertFails(update(root("alice"), reviewWrite("alice", { createdAt: 1000 }))));

await t("Eve (blocată) nu poate scrie", () => assertFails(update(root("eve"), reviewWrite("eve"))));
await admin((d) => update(ref(d), { "reviews/s1/eve": { stars: 1, text: "", createdAt: 1, updatedAt: 1, name: "Eve", xp: 10 }, "userReviews/eve/s1": true }));
await t("Eve (blocată) își poate șterge recenzia", () => assertSucceeds(update(root("eve"), { "reviews/s1/eve": null, "userReviews/eve/s1": null })));

console.log("Citire");
await t("oricine citește ultimele 50 de recenzii", () => assertSucceeds(get(query(ref(db(null), "reviews/s1"), orderByChild("updatedAt"), limitToLast(50)))));
await t("citirea a 100 deodată refuzată", () => assertFails(get(query(ref(db(null), "reviews/s1"), orderByChild("updatedAt"), limitToLast(100)))));
await t("citirea fără limită refuzată", () => assertFails(get(ref(db(null), "reviews/s1"))));
await t("recenzia proprie se citește direct", () => assertSucceeds(get(ref(db("alice"), "reviews/s1/alice"))));
await t("indexul altcuiva nu se citește", () => assertFails(get(ref(db("bob"), "userReviews/alice"))));
await t("clasamentul din 1.4 merge la fel", () => assertSucceeds(get(query(ref(db(null), "users"), orderByChild("xp"), limitToLast(50)))));

console.log("Răspunsuri");
await t("Bob răspunde la recenzia Alicei", () => assertSucceeds(update(root("bob"), replyWrite("bob", "alice", "r1"))));
await cool("bob");
await t("răspuns în numele altcuiva refuzat", () => assertFails(update(root("bob"), { ...replyWrite("alice", "alice", "r2"), [`rateLimits/bob`]: TS })));
await t("răspuns la o recenzie inexistentă refuzat", () => assertFails(update(root("bob"), replyWrite("bob", "nimeni", "r3"))));
await t("răspuns gol refuzat", () => assertFails(update(root("bob"), replyWrite("bob", "alice", "r4", { text: "" }))));
await t("răspuns de 301 caractere refuzat", () => assertFails(update(root("bob"), replyWrite("bob", "alice", "r5", { text: "x".repeat(301) }))));
await t("Alice nu poate modifica răspunsul lui Bob", async () => {
  await cool("alice");
  await assertFails(update(root("alice"), { "replies/s1/alice/r1/text": "schimbat", "rateLimits/alice": TS }));
});
await t("oricine citește răspunsurile unui local", () => assertSucceeds(get(ref(db(null), "replies/s1"))));
await t("Bob își șterge răspunsul", () => assertSucceeds(update(root("bob"), { "replies/s1/alice/r1": null, "userReplies/bob/s1/alice/r1": null })));
await cool("bob");
await update(root("bob"), replyWrite("bob", "alice", "r6"));
await t("autoarea recenziei șterge tot firul", () => assertSucceeds(remove(ref(db("alice"), "replies/s1/alice"))));

console.log("Raportare și admin");
const report = (uid, over = {}) => ({
  "reports/rep1": { storeKey: "s1", reviewUid: "alice", reporterUid: uid, reason: "Limbaj urât", createdAt: TS, ...over },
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
await t("Bob nu poate ascunde recenzii", () => assertFails(set(ref(db("bob"), "hidden/s1/alice"), true)));
await t("adminul ascunde recenzia", () => assertSucceeds(set(ref(db("boss"), "hidden/s1/alice"), true)));
await t("oricine vede ce e ascuns", () => assertSucceeds(get(ref(db(null), "hidden/s1"))));
await t("Bob nu poate bloca pe nimeni", () => assertFails(set(ref(db("bob"), "banned/alice"), true)));
await t("adminul îl blochează pe Bob", () => assertSucceeds(set(ref(db("boss"), "banned/bob"), true)));
await cool("bob");
await t("Bob (blocat) nu poate răspunde", () => assertFails(update(root("bob"), replyWrite("bob", "alice", "r8"))));
await t("Bob (blocat) nu poate scrie recenzii", () => assertFails(update(root("bob"), reviewWrite("bob"))));
await t("Bob vede că e blocat",() => assertSucceeds(get(ref(db("bob"), "banned/bob"))));
await t("Alice nu vede cine e blocat", () => assertFails(get(ref(db("alice"), "banned/bob"))));
await t("nimeni nu se face singur admin", () => assertFails(set(ref(db("alice"), "admins/alice"), true)));
await t("adminul își vede rolul", () => assertSucceeds(get(ref(db("boss"), "admins/boss"))));

console.log("Ștergerea contului");
await cool("bob");
await admin((d) => set(ref(d, "banned/bob"), null));
await update(root("bob"), replyWrite("bob", "alice", "r7"));
await t("Bob își șterge tot (profil, răspunsuri, indexuri)", () => assertSucceeds(update(root("bob"), {
  "users/bob": null, "replies/s1/alice/r7": null, "userReplies/bob": null, "rateLimits/bob": null,
})));
await t("Alice își șterge tot (profil, recenzie, indexuri)", () => assertSucceeds(update(root("alice"), {
  "users/alice": null, "reviews/s1/alice": null, "userReviews/alice": null, "rateLimits/alice": null,
})));

console.log(`\n${passed} trecute, ${failed} picate`);
await env.cleanup();
process.exit(failed ? 1 : 0);
