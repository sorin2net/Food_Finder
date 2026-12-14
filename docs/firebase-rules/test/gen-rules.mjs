// Construiește ../rules-1.5.json din ../rules-1.4.json (publicate) plus nodurile pentru recenzii.
// Rulare: node gen-rules.mjs. Localul e identificat prin oraș + cheie (StoresByCity/{oraș}/{cheie}).
import fs from "node:fs";

const base = JSON.parse(fs.readFileSync(new URL("../rules-1.4.json", import.meta.url), "utf8"));
const R = base.rules;
const other = R.$other;
delete R.$other;

const q = (s) => `'${s}'`;
/** newData.parent() de n ori: de la locul regulii până la rădăcina datelor după scriere. */
const up = (n) => "newData" + ".parent()".repeat(n);
const ADMIN = "root.child('admins/' + auth.uid).val() === true";
const BANNED = "root.child('banned/' + auth.uid).exists()";
const STORE = "$city + '/' + $store";
const storeExists = `root.child('StoresByCity/' + ${STORE}).exists()`;
/** Limita anti-spam: rateLimits/{uid} = now în aceeași operație, cel puțin 10 s după scrierea anterioară. */
const rate = (newRoot, uid) =>
  `${newRoot}.child('rateLimits/' + ${uid}).val() === now && (!root.child('rateLimits/' + ${uid}).exists() || now - root.child('rateLimits/' + ${uid}).val() >= 10000)`;
const created = "(!data.exists() && newData.val() === now) || (data.exists() && newData.val() === data.val())";

// reviews/$city/$store/$uid: rădăcina e la 4 niveluri deasupra recenziei, 5 deasupra unui câmp.
const statsPath = `'reviewStats/' + ${STORE}`;
const oldStat = (f) => `(root.child(${statsPath} + '/${f}').exists() ? root.child(${statsPath} + '/${f}').val() : 0)`;
const newStat = (f) => `${up(4)}.child(${statsPath} + '/${f}').val()`;
const statsMatchReview =
  `${newStat("count")} === ${oldStat("count")} + (newData.exists() ? 1 : 0) - (data.exists() ? 1 : 0) && ` +
  `${newStat("sum")} === ${oldStat("sum")} + (newData.exists() ? newData.child('stars').val() : 0) - (data.exists() ? data.child('stars').val() : 0)`;
const profileField = (f) => `${up(5)}.child('users/' + $uid + '/${f}').val()`;

const rules = {};
for (const [k, v] of Object.entries(R)) rules[k] = v;

rules.reviews = { $city: { $store: {
  ".read": "query.orderByChild == 'updatedAt' && query.limitToLast <= 50",
  ".indexOn": ["updatedAt"],
  $uid: {
    ".read": true,
    ".write": `auth != null && auth.uid === $uid && (!newData.exists() || !${BANNED}) && ${statsMatchReview}`,
    ".validate": `newData.hasChildren(['stars', 'text', 'createdAt', 'updatedAt', 'name', 'xp']) && ${storeExists} && ${rate(up(4), "$uid")} && ${up(4)}.child('userReviews/' + $uid + '/' + ${STORE}).val() === true`,
    stars: { ".validate": "newData.isNumber() && newData.val() >= 1 && newData.val() <= 5 && newData.val() % 1 === 0" },
    text: { ".validate": "newData.isString() && newData.val().length <= 500" },
    createdAt: { ".validate": created },
    updatedAt: { ".validate": "newData.val() === now" },
    name: { ".validate": `newData.isString() && newData.val() === ${profileField("name")}` },
    photoUrl: { ".validate": `newData.isString() && newData.val() === ${profileField("photoUrl")}` },
    xp: { ".validate": `newData.isNumber() && newData.val() === ${profileField("xp")}` },
    $other: { ".validate": false },
  },
} } };

// reviewStats/$city/$store: rădăcina e la 3 niveluri. Se schimbă doar odată cu recenzia celui care scrie.
const oldR = `root.child('reviews/' + ${STORE} + '/' + auth.uid)`;
const newR = `${up(3)}.child('reviews/' + ${STORE} + '/' + auth.uid)`;
const d = (f) => `(data.child('${f}').exists() ? data.child('${f}').val() : 0)`;
rules.reviewStats = { $city: { $store: {
  ".read": true,
  ".write": "auth != null && newData.exists()",
  ".validate":
    `newData.hasChildren(['count', 'sum']) && ${storeExists} && ` +
    `newData.child('count').val() === ${d("count")} + (${newR}.exists() ? 1 : 0) - (${oldR}.exists() ? 1 : 0) && ` +
    `newData.child('sum').val() === ${d("sum")} + (${newR}.exists() ? ${newR}.child('stars').val() : 0) - (${oldR}.exists() ? ${oldR}.child('stars').val() : 0)`,
  count: { ".validate": "newData.isNumber() && newData.val() >= 0 && newData.val() % 1 === 0" },
  sum: { ".validate": "newData.isNumber() && newData.val() % 1 === 0 && newData.val() >= newData.parent().child('count').val() && newData.val() <= newData.parent().child('count').val() * 5" },
  $other: { ".validate": false },
} } };

// userReviews/$uid/$city/$store = true: indexul pentru ștergerea contului.
rules.userReviews = { $uid: {
  ".read": "auth != null && auth.uid === $uid",
  ".write": "auth != null && auth.uid === $uid",
  $city: { $store: { ".validate": `newData.val() === true && ${up(4)}.child('reviews/' + ${STORE} + '/' + $uid).exists()` } },
} };

// replies/$city/$store/$reviewUid/$replyId: rădăcina e la 5 niveluri deasupra răspunsului.
rules.replies = { $city: { $store: {
  ".read": true,
  $reviewUid: {
    ".write": "auth != null && auth.uid === $reviewUid && !newData.exists()",
    $replyId: {
      ".write": `auth != null && ((!newData.exists() && data.child('uid').val() === auth.uid) || (!${BANNED} && (data.exists() ? data.child('uid').val() === auth.uid : newData.child('uid').val() === auth.uid)))`,
      ".validate":
        `newData.hasChildren(['uid', 'name', 'text', 'createdAt']) && ${up(5)}.child('reviews/' + ${STORE} + '/' + $reviewUid).exists() && ` +
        `${rate(up(5), "auth.uid")} && ${up(5)}.child('userReplies/' + auth.uid + '/' + ${STORE} + '/' + $reviewUid + '/' + $replyId).val() === true`,
      uid: { ".validate": "newData.val() === auth.uid" },
      name: { ".validate": `newData.isString() && newData.val() === ${up(6)}.child('users/' + auth.uid + '/name').val()` },
      text: { ".validate": "newData.isString() && newData.val().length > 0 && newData.val().length <= 300" },
      createdAt: { ".validate": created },
      $other: { ".validate": false },
    },
  },
} } };

rules.userReplies = { $uid: {
  ".read": "auth != null && auth.uid === $uid",
  ".write": "auth != null && auth.uid === $uid",
  $city: { $store: { $reviewUid: { $replyId: {
    ".validate": `newData.val() === true && ${up(6)}.child('replies/' + ${STORE} + '/' + $reviewUid + '/' + $replyId + '/uid').val() === $uid`,
  } } } },
} };

rules.reports = {
  ".read": `auth != null && ${ADMIN}`,
  $reportId: {
    ".write": `auth != null && ((!data.exists() && newData.exists()) || (!newData.exists() && ${ADMIN}))`,
    ".validate":
      `newData.hasChildren(['city', 'storeKey', 'reviewUid', 'reporterUid', 'reason', 'createdAt']) && ` +
      `root.child('StoresByCity/' + newData.child('city').val() + '/' + newData.child('storeKey').val()).exists() && ${rate(up(2), "auth.uid")}`,
    city: { ".validate": "newData.isString() && newData.val().length <= 60" },
    storeKey: { ".validate": "newData.isString() && newData.val().length <= 120" },
    reviewUid: { ".validate": "newData.isString() && newData.val().length <= 128" },
    replyId: { ".validate": "newData.isString() && newData.val().length <= 128" },
    reporterUid: { ".validate": "newData.val() === auth.uid" },
    reason: { ".validate": "newData.isString() && newData.val().length > 0 && newData.val().length <= 200" },
    createdAt: { ".validate": "newData.val() === now" },
    $other: { ".validate": false },
  },
};

rules.hidden = { $city: { $store: { ".read": true, $id: { ".write": `auth != null && ${ADMIN}`, ".validate": "newData.val() === true" } } } };
rules.banned = { $uid: { ".read": `auth != null && (auth.uid === $uid || ${ADMIN})`, ".write": `auth != null && ${ADMIN}`, ".validate": "newData.val() === true" } };
rules.admins = { $uid: { ".read": "auth != null && auth.uid === $uid", ".write": false } };
rules.rateLimits = { $uid: { ".read": "auth != null && auth.uid === $uid", ".write": "auth != null && auth.uid === $uid", ".validate": "newData.val() === now" } };
rules.$other = other;

base.rules = rules;
fs.writeFileSync(new URL("../rules-1.5.json", import.meta.url), JSON.stringify(base, null, 2) + "\n");
console.log("rules-1.5.json scris");
