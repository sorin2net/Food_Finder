# Plan versiunea 1.5: recenzii (scris pe 11.12.2026, la lansarea 1.4)

Documentul spune tot ce trebuie știut ca să facem recenziile fără să mai căutăm prin cod. Regulile de lucru rămân: un punct o dată, testat pe emulator, totul pe planul gratuit Spark, nimic publicat în Play sau în regulile Firebase fără acordul utilizatorului.

## Ce există deja după 1.4 (pe ce construim)
- Conectare cu Google: `auth/AccountManager.kt` (Credential Manager, `user` ca StateFlow, `signIn`, `signOut`, `deleteAccount`).
- Profil public: `users/{uid}` = `name` (max 20), `photoUrl`, `city`, `xp`, `updatedAt`. Scris de `auth/CloudProfile.kt`, într-o singură operație cu `leaderboard/{oraș}/{uid}`.
- Rangul se calculează din XP cu `domain/Xp.rankFor(xp)`; nu se salvează separat.
- Ecranul localului: `screens/detail/StoreDetailScreen.kt`. Recenziile intră aici, sub secțiunea „Adresă” și deasupra rândului de raportare.
- Identificatorul localului: `storeFirebaseKey` (cheia din `StoresByCity/{oraș}/...`), deja folosit de favorite și de `Screen.Detail`.
- Reguli: `docs/firebase-rules/rules-1.4.json` (publicate). Orice regulă nouă se adaugă în acest fișier, se face backup la cele publicate, apoi se publică doar cu acordul utilizatorului.
- Termenii și politica (`docs/termeni-1.4.txt`, `docs/politica-confidentialitate-1.4.txt`, plus pagina `hosting/public/confidentialitate.html`) trebuie actualizate pentru recenzii, vezi mai jos.

## Ce vrea utilizatorul
- Fără cont nu poți scrie recenzii (doar le citești).
- Stele de la 1 la 5, text, data și ora, numele, poza și rangul autorului.
- Răspunsuri la recenzii.
- Media stelelor afișată la local (în ecranul localului și, dacă se poate ieftin, în liste).
- Raportarea recenziilor; ascundere și blocare de către admin.
- Nu se afișează niciodată ratinguri sau recenzii de pe Google.

## Modelul de date propus (Realtime Database)
- `reviews/{local}/{uid}` = `{ stars: 1..5, text: max 500, createdAt, updatedAt, name, photoUrl, xp }`
  - Cheia e uid-ul, deci o singură recenzie pe local de utilizator (o poți edita sau șterge).
  - `name`, `photoUrl`, `xp` copiate din profil la scriere, ca lista să se citească dintr-o singură cerere. Regula verifică că sunt egale cu `users/{uid}`.
- `reviewStats/{local}` = `{ count, sum }` pentru medie. Fără server nu se poate actualiza sigur de către alții. Variante:
  1. Media se calculează în aplicație din recenziile citite (simplu, sigur; costă o citire a recenziilor localului când deschizi ecranul). Recomandat la început.
  2. Mai târziu, dacă trebuie media în liste: `reviewStats` actualizat în aceeași operație cu recenzia, cu regulă care verifică `count` și `sum` față de valorile vechi (+1 / -1 și diferența de stele). Fragil, de testat atent.
- `replies/{local}/{reviewUid}/{replyId}` = `{ uid, name, text: max 300, createdAt }`.
- `reports/{reportId}` = `{ storeKey, reviewUid, replyId?, reporterUid, reason, createdAt }`. Doar creare pentru utilizatori conectați; citire doar pentru admin.
- `admins/{uid}` = true. Se adaugă manual din consolă (contul utilizatorului). Niciodată scris din aplicație.
- `banned/{uid}` = true. Scris doar de admin; regulile refuză recenzii și răspunsuri de la uid-urile blocate.
- Ascundere: câmp `hidden: true` pe recenzie sau răspuns, scris doar de admin. Aplicația nu afișează ce e ascuns.

## Regulile de securitate (schiță, de testat în Rules Playground înainte de publicare)
- `reviews/$store/$uid`: `.write` doar dacă `auth.uid === $uid` și `!root.child('banned/' + auth.uid).exists()`; adminul poate scrie doar `hidden`.
- Validare: `stars` număr întreg 1..5, `text` string max 500, `createdAt` neschimbat după prima scriere, `updatedAt === now`, cel mult o scriere pe minut (`now - data.child('updatedAt').val() >= 60000`), `name`, `photoUrl`, `xp` egale cu `users/$uid`.
- `$store` trebuie să existe în `StoresByCity` (sau validare de format a cheii), ca să nu se poată crea noduri la întâmplare.
- Citire: `reviews/$store` public, dar doar ca interogare limitată (de exemplu `orderByChild('updatedAt')` cu `limitToLast <= 50`), ca la clasament.
- `reports`: `.write` doar creare (`!data.exists()`), `.read` doar admin.
- Ștergerea contului (`CloudProfile.delete`) trebuie să șteargă și recenziile și răspunsurile utilizatorului. Fără server nu putem căuta în toate localurile: ținem un index `userReviews/{uid}/{local} = true` scris odată cu recenzia, și ștergem după el.

## Costuri pe Spark
- Recenziile unui local: zeci de recenzii x ~0,5 KB, citite doar când deschizi ecranul localului. Neglijabil față de 10 GB pe lună.
- Fără Cloud Functions și fără Storage (nu există gratuit). Fără poze în recenzii.
- Limita de 100 de conexiuni simultane rămâne cea mai strânsă; citirile sunt o singură dată (nu în timp real), deci conexiunea se închide singură după un minut fără activitate.

## Interfața
- În ecranul localului: media (stele + număr), lista recenziilor (cele mai noi întâi, primele 10, „Vezi toate”), butonul „Scrie o recenzie” (pentru cine nu e conectat: „Conectează-te ca să scrii o recenzie”, care duce la Profil).
- Recenzia proprie apare prima, cu Editează și Șterge.
- Fiecare recenzie: poză, nume, rang (cu regula „???” pentru rangurile mai mari, ca în clasament), stele, data și ora, text, Răspunde, Raportează.
- Admin (doar dacă `admins/{uid}` există): pe fiecare recenzie, Ascunde și Blochează utilizatorul; un ecran simplu cu rapoartele.
- XP: se poate da XP pentru prima recenzie la un local (de exemplu 10, cu limită pe zi), adăugat în `domain/Xp.kt` și în textul „Cum câștigi XP”.

## Ce trebuie făcut în Play Console și în documente
- App content: răspuns nou la conținut generat de utilizatori (UGC): moderare, raportare, blocare. Google verifică mai atent.
- Data safety: tip nou „Other user-generated content” (recenzii, răspunsuri), colectat, opțional, App functionality.
- Termeni: secțiune despre recenzii (ce nu e permis, dreptul de a ascunde și de a bloca).
- Politica: ce se salvează la o recenzie și cât timp; se șterg odată cu contul.
- Textul din magazin și „Noutăți”, arătate utilizatorului înainte de publicare.

## Ordinea de lucru propusă
1. Modelul și regulile, testate în Rules Playground (fără publicare).
2. Citirea și afișarea recenziilor (date de test puse doar după acordul utilizatorului).
3. Scrierea, editarea și ștergerea propriei recenzii, apoi publicarea regulilor (cu acord).
4. Răspunsurile.
5. Raportare, admin, ascundere, blocare.
6. Ștergerea recenziilor odată cu contul.
7. XP pentru recenzii.
8. Documente, Data safety, UGC, texte Play, versiunea 1.5.0.

## Alte idei rămase (nu sunt cerute încă)
- Avatare desenate pentru cine nu vrea poza Google (acum se folosește imaginea implicită `R.drawable.profile`).
- Media stelelor în listele de localuri (vezi varianta 2 de la `reviewStats`).

## Pasul 1 făcut (14.12.2026): modelul și regulile, testate local
Regulile sunt în `docs/firebase-rules/rules-1.5.json` (cele din 1.4 plus nodurile de mai jos). NU sunt publicate. Se testează pe emulatorul local Firebase, nu pe baza reală: `cd docs/firebase-rules/test`, `npm install` o dată, apoi `npm test` (cere Java 21 sau mai nou: `JAVA_HOME=/c/Users/Denis/.jdks/openjdk-24`). Rezultat: vezi mai jos (69 de teste). Fișierul de reguli nu se scrie de mână: se generează din `rules-1.4.json` cu `node gen-rules.mjs` (în același dosar).

Modelul final (diferă puțin de propunerea de mai sus):
- Localul e identificat prin oraș și cheie, exact ca în `StoresByCity/{oraș}/{cheie}` (în aplicație: `store.CityKey` și `store.firebaseKey`). Nodul vechi `Stores` e gol în baza reală, deci nu se folosește. Regula cere ca `StoresByCity/{oraș}/{cheie}` să existe. Mai jos, `{local}` înseamnă `{oraș}/{cheie}`.
- `reviews/{local}/{uid}` = `stars` (întreg 1..5), `text` (max 500, poate fi gol), `createdAt`, `updatedAt`, `name`, `xp`, `photoUrl` (opțional). Numele, XP-ul și poza trebuie să fie egale cu cele din `users/{uid}` în momentul scrierii. Citire: doar `orderByChild('updatedAt')` cu `limitToLast` de cel mult 50; propria recenzie se poate citi direct.
- `userReviews/{uid}/{local}` = true: index pentru ștergerea contului. Obligatoriu în aceeași operație cu recenzia; îl citește doar proprietarul.
- `replies/{local}/{reviewUid}/{replyId}` = `uid`, `name`, `text` (1..300), `createdAt`. Citire publică pe tot localul. Doar autorul își modifică sau șterge răspunsul; autorul recenziei poate șterge tot firul de răspunsuri de sub recenzia lui. Index: `userReplies/{uid}/{local}/{reviewUid}/{replyId}` = true.
- Ascunderea nu mai e un câmp pe recenzie, ci un nod separat `hidden/{local}/{reviewUid sau replyId}` = true, scris doar de admin, citit de oricine. Așa autorul nu poate „dez-ascunde” recenzia ștergând-o și scriind-o din nou.
- `reports/{id}` = `city`, `storeKey`, `reviewUid`, `replyId` (opțional), `reporterUid`, `reason` (1..200), `createdAt`. Oricine conectat poate crea; doar adminul citește și șterge.
- `admins/{uid}` = true: adăugat doar din consolă; fiecare își poate citi doar propriul rol. `banned/{uid}` = true: scris doar de admin; cel blocat își vede starea, alții nu. Cine e blocat nu mai poate scrie recenzii sau răspunsuri, dar își poate șterge ce a scris.
- Limită anti-spam: `rateLimits/{uid}` = momentul ultimei scrieri. Orice recenzie, răspuns sau raport trebuie să-l actualizeze în aceeași operație, iar regula cere cel puțin 10 secunde de la scrierea anterioară. Ștergerile nu au limită.
- Ștergerea contului: o singură operație cu `users/{uid}`, `leaderboard/{oraș}/{uid}`, fiecare recenzie din `userReviews`, fiecare răspuns din `userReplies`, plus `userReviews/{uid}`, `userReplies/{uid}`, `rateLimits/{uid}` (testat).
- Media: `reviewStats/{local}` = `count` (câte recenzii) și `sum` (suma stelelor), citit de oricine (un nod mic, deci se poate afișa ieftin și în liste). Se actualizează în aceeași operație cu recenzia: la creare +1 și +stele, la editare doar diferența de stele, la ștergere -1 și -stele. Regulile verifică exact aceste diferențe față de valorile vechi, deci media nu poate fi umflată; nu poate fi ștearsă și nici scrisă fără o recenzie. Dacă doi utilizatori scriu în aceeași clipă, al doilea e refuzat (a calculat din media veche): aplicația citește media din nou și reîncearcă. Recenziile ascunse de admin rămân în medie (o singură recenzie pe cont, deci efectul e mic).
- Citirea recenziilor: pe pagini de câte 10, cele mai noi întâi. Prima pagină: `orderByChild('updatedAt').limitToLast(10)`. Pagina următoare: `endAt(updatedAt, cheie)` al ultimei recenzii afișate, cu `limitToLast(11)`, apoi se scoate rândul repetat. Paginile se citesc doar când apeși „Mai vechi”; înapoi („Mai noi”) se folosesc paginile deja citite. Regula (cel mult 50 pe citire) nu s-a schimbat.
- Răspunsuri: o singură recenzie pe local, dar răspunsuri câte vrei (la recenziile altora și sub propria recenzie), cu limita de 10 secunde între scrieri.
- Teste: 69 trecute, 0 picate (inclusiv media la creare, editare, ștergere, scrieri simultane și paginarea pe 25 de recenzii).

## Pasul 2 făcut (14.12.2026): citirea și afișarea recenziilor
- Cod: `domain/Review.kt` (modelul, media, textele „4,3” și „20 de recenzii”, data), `auth/ReviewsRepository.kt` (citirile), `screens/detail/ReviewsSection.kt` (secțiunea „Recenzii” din ecranul localului, sub adresă). Teste: `ReviewsTest` (5).
- Ce se vede: media cu stele și numărul de recenzii, apoi „Recenzia ta” (dacă ai scris una), apoi pagini de câte 10, cele mai noi întâi, cu „‹ Mai noi”, „Pagina N”, „Mai vechi ›”. După schimbarea paginii ecranul urcă la începutul recenziilor. Fiecare recenzie: poza, numele, rangul, stelele, data și textul. Recenziile ascunse de admin nu apar. Fără recenzii: „Încă nu sunt recenzii la acest local.” Fără internet: după 15 secunde apare „Nu am putut încărca recenziile.” cu „Reîncearcă”.
- Citirile sunt o singură dată (nu în timp real). Nu se folosește `get()`: pe un local fără recenzii nu răspundea niciodată; se folosește `addListenerForSingleValueEvent`.
- Testare pe emulatorul local Firebase, nu pe baza reală: pornești emulatorul (`firebase emulators:start --only database --project shaorma-finder` din `docs/firebase-rules/test`, cu Java 21+), pui date de test cu `node seed-demo.mjs iasi/store_31 [uid-ul tău]` (24 de recenzii, una ascunsă), apoi construiești aplicația debug cu `./gradlew assembleDebug -PreviewsEmulator=true`. Așa doar recenziile se citesc din emulator (`10.0.2.2:9000`); restul aplicației folosește baza reală. Build-ul release citește mereu baza reală.
- Testat pe emulatorul Android: media 4,1 din 24, paginile 1, 2, 3 și înapoi, recenzia ascunsă lipsește, „Recenzia ta” apare sus și nu se repetă în listă, un local fără recenzii, nicio eroare.
- Atenție: până la publicarea regulilor 1.5, în baza reală citirea recenziilor e refuzată, deci în release secțiunea ar arăta „Nu am putut încărca recenziile.” Regulile se publică la pasul 3, cu acord și după o copie de siguranță.

## Pasul 3 făcut (14.12.2026): scrierea, editarea și ștergerea propriei recenzii
- Cod: `ReviewsRepository.save` și `delete`, `Reviews.statsAfter` și `cleanText` (cu teste), editorul și butoanele din `ReviewsSection`. Conectarea cu Google e acum în `DashboardViewModel.signInWithGoogle`, folosită din Profil și din recenzii; după conectare profilul online e scris imediat (recenzia copiază numele și XP-ul din el).
- Ce se vede: fără cont, „Conectează-te cu Google ca să scrii o recenzie” (conectarea se face pe loc, fără să mergi în Profil). Cu cont și fără recenzie, „Scrie o recenzie”. Cu recenzie, „Recenzia ta” cu „Editează” și „Șterge”. Editorul: 5 stele (obligatoriu, cu text „Slabă” ... „Excelentă”), text opțional cu numărătoare până la 500, nota „Recenzia apare cu numele și poza din profilul tău.” Ștergerea cere confirmare și șterge și răspunsurile de sub recenzie.
- O singură operație scrie recenzia, media (`reviewStats`), indexul `userReviews` și `rateLimits`. Dacă media s-a schimbat între timp, se citește din nou și se reîncearcă (de cel mult 3 ori). Mesaje: prea repede (sub 10 secunde), profil încă nesalvat, cont blocat, fără internet.
- Testat pe emulatorul Android cu emulatorul local Firebase: scriere (media 23 -> 24, suma +4), editare (4 -> 2 stele, suma -2), a doua salvare în 10 secunde refuzată cu mesaj, ștergere (media înapoi la 23, indexul șters), cont blocat (mesaj, nimic scris), conectare din recenzii, fără nicio eroare. Datele de test: `node seed-demo.mjs iasi/store_31 [uid] --fara-recenzia-mea` (pune și profilul de test `users/{uid}`).
- Limită cunoscută a emulatorului local Firebase: după deconectare (uneori și după conectare), conexiunea către emulator nu mai răspunde (citirile ajung la „Reîncearcă” după 15 secunde) până la repornirea aplicației. Pe baza reală nu se întâmplă: verificat cu un build debug care citește baza reală (răspunde imediat și după conectare, și după deconectare). Pentru teste pe emulator: după schimbarea contului, repornește aplicația. Mesajul „View does not exist but we have a tag” din jurnal apare și la clasament, la deconectare, și nu are efect.
- Verificarea codului (14.12.2026), corectat:
  - dacă lista recenziilor ascunse nu se poate citi, nu arătăm recenziile (altfel ar apărea și cele ascunse);
  - cu exact 10 recenzii nu mai apare „Mai vechi” către o pagină goală (din media știm totalul);
  - dacă o pagină mai veche nu se poate citi, apare un mesaj;
  - după o salvare reușită, dacă recitirea nu merge, „Recenzia ta” arată ce tocmai ai scris (nu dispare);
  - ieșirea de pe ecran în timpul salvării nu mai arată greșit „Nu am putut salva”;
  - la schimbarea contului nu mai apare, pentru o clipă, recenzia contului de dinainte.
  Retestat pe emulator: paginile 1, 2, 3, recenzia ascunsă lipsește, 10 recenzii fără „Mai vechi”, scriere, editare, ștergere, media corectă la fiecare pas. 79 de teste unitare trec.
- Rămas din pasul 3: publicarea regulilor `rules-1.5.json` în Firebase, doar cu acord și după o copie de siguranță a regulilor și a datelor.

Următorul pas: 4. răspunsurile.
