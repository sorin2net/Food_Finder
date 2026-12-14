// Pune recenzii de test în emulatorul local Firebase (NU în baza reală), ca să vedem ecranul în aplicație.
// Pornire: emulatorul deja pornit (firebase emulators:start --only database --project demo-shaorma),
// apoi: node seed-demo.mjs [oraș/cheie] [uid-ul tău, opțional] [--fara-recenzia-mea].
// Cu uid, pune și profilul tău de test (users/{uid}), din care aplicația copiază numele și XP-ul în recenzie.
import fs from "node:fs";

const NS = "shaorma-finder-default-rtdb";
const HOST = "http://127.0.0.1:9000";
const args = process.argv.slice(2);
const withoutMine = args.includes("--fara-recenzia-mea");
const [store = "iasi/store_31", myUid] = args.filter((a) => !a.startsWith("--"));
const [city, key] = store.split("/");

async function put(path, body) {
  const res = await fetch(`${HOST}/${path}.json?ns=${NS}`, {
    method: "PUT",
    headers: { Authorization: "Bearer owner" },
    body: typeof body === "string" ? body : JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`${path}: ${res.status} ${await res.text()}`);
}

await put(".settings/rules", fs.readFileSync(new URL("../rules-1.5.json", import.meta.url), "utf8"));

const names = ["Andrei", "Maria", "Ionuț", "Elena", "Vlad", "Ioana", "Radu", "Ana", "Mihai", "Cristina", "Paul", "Diana",
  "Alex", "Bianca", "Tudor", "Raluca", "Sorin", "Gabriela", "Cosmin", "Larisa", "Florin", "Oana", "Dragoș"];
const texts = ["Foarte bună, carne multă și sos pe gustul meu.", "Porție mare, preț corect.", "Cam multă ceapă, dar per total ok.",
  "Cea mai bună din zonă!", "Am așteptat 20 de minute, dar a meritat.", "", "Lipie crocantă, recomand.",
  "Prea sărată pentru mine.", "Livrare rapidă, totul cald.", "Personal foarte amabil."];
const now = Date.now();
const reviews = {};
let count = 0, sum = 0;
names.forEach((name, i) => {
  const uid = `demo${String(i + 1).padStart(2, "0")}`;
  const stars = [5, 4, 5, 3, 4, 5, 2, 4, 5, 4, 3, 5][i % 12];
  const t = now - i * 7 * 3600 * 1000;
  reviews[uid] = { stars, text: texts[i % texts.length], createdAt: t, updatedAt: t, name, xp: [5, 60, 160, 400, 900][i % 5] };
  count++; sum += stars;
});
if (myUid) await put(`users/${myUid}`, { name: "Dumitriu Denis", xp: 85 });
if (myUid && !withoutMine) {
  reviews[myUid] = { stars: 5, text: "Recenzia mea de test.", createdAt: now - 3600000, updatedAt: now - 3600000, name: "Dumitriu Denis", xp: 85 };
  count++; sum += 5;
}

await put(`StoresByCity/${city}/${key}`, { Title: "local de test" });
await put(`userReviews`, null);
await put(`rateLimits`, null);
await put(`reviews/${city}/${key}`, reviews);
await put(`reviewStats/${city}/${key}`, { count, sum });
// O recenzie ascunsă de admin, ca să verificăm că nu apare.
await put(`hidden/${city}/${key}`, { demo03: true });
console.log(`gata: ${count} recenzii la ${store}, media ${(sum / count).toFixed(2)}, ascunsă: demo03`);
