# Plan aplicație Shaorma Finder

Fișier de lucru pentru Claude: ce e făcut, ce urmează și cum vrem să fie făcut.
Se citește la începutul fiecărei sesiuni și se actualizează după fiecare pas terminat.

## Reguli de lucru

- Datele cu orașele și locațiile le pun alți agenți în Firebase. Claude lucrează doar la aplicație.
- Ultima stare a datelor: `locatii/shaorma-finder-default-rtdb-export.json` (pe 10.12.2026: 17 orașe, 1076 locații, Ilfov separat de București).
- Un punct pe rând. Întâi analiză, apoi implementare, apoi test pe emulator.
- Înainte de orice update în Google Play, utilizatorul vede textul complet al descrierii și al noutăților și confirmă.
- Git: Claude nu dă niciodată add, commit sau push. Îi dă utilizatorului comenzile.
- Orice modificare în Firebase (date sau reguli) se face doar cu acordul explicit al utilizatorului, cu backup înainte.
- Fără costuri: planul Firebase rămâne Spark (gratuit).
- Din `locatii/` se șterge doar după ce utilizatorul confirmă lista (îl folosesc și alți agenți).
- Cheile locațiilor (ex: `iasi_mesopotamia_moldova_mall`) nu trebuie schimbate: favoritele userilor sunt salvate după cheie.

## Cele 7 puncte

### 1. Nodul vechi `Stores` (doar Iași)
- Îl folosesc doar userii cu v1.1.0. v1.2.0 citește `Cities` și `StoresByCity`.
- Utilizatorul spune (10.12) că lumea a dat update. Ștergerea nodului din Firebase se face doar cu acordul lui explicit.
- Starea: FĂCUT (10.12). Nodul `/Stores` (72 localuri Iași) a fost șters din consolă după backup în `locatii/backup-firebase/inainte-stergere-Stores/`. Versiunile 1.0.1 și 1.1.0 păstrează datele din cache, fără erori. Codul de rezervă care citește `Stores` (StoreRepository) se poate scoate la o versiune viitoare.

### 2. Căutare la alegerea orașului
- Există deja în v1.2.0 (bara apare când sunt peste 6 orașe).
- Starea: FĂCUT.

### 3. Descărcări economice
- Se descarcă doar orașul activ. La „Toate orașele” se descarcă doar orașele lipsă sau vechi.
- Valabilitate date: 12 ore (era 6).
- Fără acces la locație: nu se mai descarcă toate orașele, userul alege orașul.
- „Lângă mine” departe de toate orașele: se descarcă cel mai apropiat oraș, nu toate.
- Când revine internetul, se descarcă automat orașul ales.
- Favoritele cu chei mutate (ex: `bucuresti_x` devenit `ilfov_x`) se recuperează automat.
- Categoriile și bannerele: cel mult o dată la 12 ore, nu la fiecare oraș nou.
- Starea: FĂCUT în cod (10.12), testat pe emulator, nepublicat. Fișiere: `Cities.kt`, `StoreRepository.kt`, `DashboardViewModel.kt`, `FavoriteKeys.kt`, `CitySelector.kt`.

### 4. Ecran de detalii + recenzii
- 4a: ecran nou la apăsarea pe local (poză, adresă, oraș, program, preț, carne, categorii, Wolt/Glovo/Bolt, favorite, sunat, raportare, buton „Vezi pe hartă”).
- 4b: recenzii 1-5 stele + comentariu. Plan: Firebase Realtime Database + Anonymous Auth (fără cont), o recenzie per user per local, avatare dintr-un set al aplicației (Storage cere plan plătit), buton de raportare obligatoriu (regulile Google Play pentru conținut generat de useri), termeni actualizați. Rating și număr de recenzii descărcate cu orașul, comentariile doar la deschiderea localului. Popularitatea după recenzii și deschideri, în locul IsPopular.
- Starea: NEÎNCEPUT (după 3, 5, 6, 7).

### 5. XP nou
- Mai multe ranguri, XP mai greu de obținut, limite pe zi, XP pentru reclame și (mai târziu) recenzii.
- XP-ul stă doar pe telefon.
- Reguli în `domain/Xp.kt`: vizită zilnică 5, minut în aplicație 1 (max 10/zi), local deschis 2 (max 5 diferite/zi), favorit nou 5 (o dată pe local), roata 3 (o dată/zi), reclamă 25 (max 4/zi). Recenzia (mai târziu): propus 20, o dată pe local.
- 10 ranguri: La Dietă 0, Ciugulitor 150, Pofticios 400, Mâncăcios 800, Gurmand 1500, Devorator 2500, Maestru al Lipiei 4000, Pașa Shaormei 6000, Vizir al Kebabului 9000, Sultan 13000. Punctele vechi rămân.
- Profil: „Încă X XP până la ...” și lista „Cum câștigi XP”.
- Starea: FĂCUT în cod (10.12), testat pe emulator, nepublicat.

### 6. Reclamă cu recompensă („Ajută-mă gratuit”)
- Doar la cererea userului, din Suport. Niciodată reclame puse în fața userului.
- AdMob Rewarded + fereastra de consimțământ GDPR (UMP). Userul primește XP, cu limită pe zi.
- În cod: ID-uri de test până când utilizatorul are cont AdMob. ID-urile reale vin din `local.properties`.
- Pași pentru utilizator: cont AdMob, aplicație și unitate „Rewarded”, `app-ads.txt` pe un site, mesaj GDPR în AdMob, „Conține reclame” și Data safety în Play Console, statut de trader.
- Cod: `utils/RewardedAds.kt`, butonul din `SupportScreen.kt`. În debug merge cu reclame de test (verificat: fereastra GDPR, reclama, +25 XP). În release butonul apare doar dacă `ADMOB_REWARDED_ID` e în `local.properties` (plus `ADMOB_APP_ID`). Aplicația release crește de la 2,9 la 4,6 MB.
- 10.12: cont AdMob pe contul de Play. App ID `ca-app-pub-2953739211822041~9137055072`, unitate Rewarded „Ajuta-ma gratuit” `ca-app-pub-2953739211822041/7741754919` (25 XP). Mesaj GDPR publicat. ID-urile sunt în `local.properties`; debug rămâne pe ID-urile de test. Release verificat cu ID-urile reale.
- Rămâne: `app-ads.txt` publicat pe Firebase Hosting (folderul `hosting/`, comenzile le dă utilizatorul), site-ul `https://shaorma-finder.web.app` trecut în Play Console, „Conține reclame” și Data safety, apoi verificarea aplicației în AdMob.
- 10.12 (după-amiază): `app-ads.txt` online pe `https://shaorma-finder.web.app`, site trecut în Play Console (publicat). În App content: „Conține reclame”, Advertising ID cu scop Advertising, Data safety cu Device IDs pentru Advertising și Fraud prevention. Salvate, NETRIMISE la review: se trimit odată cu versiunea 1.3.0. Play Console e pe contul denisdumitriu95, AdMob pe dumitriudenisgabriel.
- Rămâne: AdMob să citească `app-ads.txt` (Check for updates din nou, poate dura până la o zi), apoi aprobarea aplicației în AdMob.
- Tot în App content: declarația „Location permissions” (termen 28.01.2027) și „App-level trader status”.
- Starea: aproape gata.

### 7. Roata, FAQ, raportare
- Roata: când orașul ales nu e orașul în care e userul, alege din tot orașul, nu doar din cele mai apropiate 20.
- FAQ actualizat cu informații utile.
- Buton „Raportează o greșeală” la fiecare local (email completat cu localul și orașul) și „Lipsește o shaormerie?” în Suport.
- Starea: FĂCUT în cod (10.12), testat pe emulator, nepublicat. Când apare ecranul de detalii (4a), butonul de raportare se mută acolo.

### Extra
- Numele lungi pe cardurile din categorii lungeau cardul: cardul „populare” are acum lățime fixă, în grile umple celula (`PopularList.kt`).
- Starea: FĂCUT (10.12), testat pe emulator.

## Jurnal
- 10.12.2026: analiza celor 7 puncte, plan scris. Făcute în cod 3, 5, 6, 7 și cardurile; 46 teste unitare trec, build debug și release trec, verificat pe emulator. Nimic publicat, nimic comis.
- Urmează: versiunea nouă (versionCode 6) după contul AdMob sau fără reclame; textul pentru Play se arată utilizatorului înainte. Apoi 4a (ecran detalii).

- 10.12.2026 (seara): contul AdSense vechi (denisdumitriu95, pub-5084351633126275, 0 €) nu se poate închide: Google cere identitate verificată, care apare abia la pragul de plată. Rămâne deschis; dacă AdMob reclamă cont duplicat, se scrie la suportul AdSense. Versiunea 1.3.0 (versionCode 6): teste 46/46, AAB semnat, release testat pe emulator (reclamă: no fill, normal pentru unitate nouă, fără fereastră GDPR încă). Textul Play în `docs/play-1.3.0.md`, așteaptă confirmarea.

## Cereri noi (11.12.2026), doar analiză, neîncepute
- A. Recenzii: stele 1-5, comentariu, răspunsuri, nume, data și ora, rang; rating mediu la local; raportare, ștergere, banare.
- B. Clasament în Profil: „Orașul meu” (implicit) și „Toată țara”, ordonat după XP, cu nume, poză și rang.
- C. Comutator în Profil pentru reclame în timpul folosirii (interstitial), oprit implicit, rar.
- Condiții: A și B cer conturi (Firebase Auth, Google Sign-In) și XP salvat în Firebase. Pe Spark nu avem Cloud Functions și nici Storage nou, deci: moderare prin reguli + cont de admin în aplicație, poze de profil mici în RTDB sau avatare predefinite. Google Play cere pentru conținut de la utilizatori: raportare, blocare, moderare, ștergerea contului din aplicație și de pe web, Data safety și politica de confidențialitate actualizate.
- Ordine propusă: 1.3.0 publicat, C (1.3.1), 4a ecran detalii, conturi + XP în cloud, A, B.

## C. Comutator reclame în aplicație: FĂCUT (11.12.2026), intră în 1.3.0
- Ordinea s-a schimbat la cererea utilizatorului: întâi comutatorul, apoi publicarea 1.3.0. Restul rămâne: 4a ecran detalii, conturi + XP în cloud, A recenzii, B clasament.
- Unitate AdMob nouă „Reclame in aplicatie” (interstitial) `ca-app-pub-2953739211822041/8379817655`, cu limită în AdMob de o afișare pe utilizator la 10 minute. ID-ul e în `local.properties` (`ADMOB_INTERSTITIAL_ID`); debug folosește ID-ul de test.
- Cod: `domain/AdPacing.kt` (regula: nimic în primele 3 minute după pornire, apoi cel mult una la 10 minute), `utils/AdsCore.kt` (acord GDPR și inițializare comune), `utils/InterstitialAds.kt`, cardul „Reclame în aplicație” din `ProfileScreen.kt`. Reclama apare doar când ieși de pe un local (pauză naturală), niciodată peste o acțiune.
- Comutatorul e oprit implicit. La pornire cere acordul GDPR; fără acord rămâne oprit.
- Testat pe emulator (debug, reclame de test): fereastra GDPR, mesajul de mulțumire, fără reclamă în primele 3 minute, reclama de test după 3 minute, nicio reclamă imediat după (pauza de 10 minute), setarea rămâne după repornire, oprirea merge, fără erori. 50 de teste unitare trec, AAB release construit.

## 1.3.0 trimisă la review (11.12.2026)
- În Play Console: versiunea 6 (1.3.0) pe producție, cu lansare completă după aprobare (Managed publishing oprit, deci apare singură după review). Noutățile și descrierea sunt cele din `docs/play-1.3.0.md`.
- Capturi noi pentru Play (7, 1080x1920, cu titlu auriu deasupra), în `docs/play-capturi/`. Înlocuiesc cele 7 vechi (371x780). Făcute pe emulator la ora 19:00, ca să apară localuri deschise.
- Declarații trimise odată cu versiunea: reclame, Data safety (Device IDs), Advertising ID, statut de comerciant (da, se aplică), permisiuni de locație (Search nearby, cu explicația de ce trebuie locația precisă).
- Observație de reparat mai târziu: unele localuri nu au poză (Kiwan's în lista „populare”, Mado) și apare un dreptunghi gri; „Vezi toate” nu păstrează filtrul „Deschise acum”.

## Cele două bug-uri din 1.3.0: REPARATE (11.12.2026), intră în 1.4
- Poze lipsă (dreptunghi gri): pozele erau bune pe server (Cloudinary răspunde 200), dar când rețeaua e lentă sau cade, nu exista nimic de arătat și nicio reîncercare. Acum toate pozele de local trec prin `screens/common/RemoteStoreImage.kt`: iconiță de tacâmuri cât se încarcă, două reîncercări automate, iar când revine internetul se cer din nou singure (`utils/NetworkReconnects.kt`). Folosit în Populare, În apropiere, „Vezi toate” și roată.
- „Vezi toate” ignora filtrele: acum primește aceleași filtre ca ecranul categoriei (Deschise acum, subcategorie, căutare), prin `domain/StoreFilter.kt` (5 teste în `StoreFilterTest`). Titlul arată „Deschise acum” când filtrul e pornit.
- În plus: la întoarcerea din „Vezi toate” sau de pe hartă, ecranul categoriei își păstrează filtrele, căutarea și subcategoria (înainte se resetau).
- Testat pe emulator: filtru pornit + Pui, „Vezi toate” la ambele liste, înapoi; poze fără internet (iconiță), apoi cu internet (se încarcă singure); roata. 55 de teste unitare trec, fără erori în logcat.
- Rămâne mic: iconițele subcategoriilor (Pui, Vită...) nu au încă iconiță de rezervă când lipsește internetul.

## 4a. Ecran de detalii pentru local: FĂCUT (11.12.2026), intră în 1.4
- Apăsarea pe un local (liste, „Vezi toate”, favorite, roată, căutare) deschide acum `screens/detail/StoreDetailScreen.kt`, nu direct harta. Pe ecran: poză mare, favorit, stare (deschis/închis), distanță, preț, tip (dine-in, takeaway), butoanele Navighează, Sună, Trimite, livrare (Wolt, Glovo...) și site, etichete (Pui, Vită...), programul pe toată săptămâna cu ziua de azi evidențiată, adresa cu o hartă mică și butonul „Vezi pe hartă”, raportarea.
- Programul pe săptămână grupează zilele la fel („Luni - Vineri”, „Zilnic”): `OpeningHours.weekRows`, 4 teste în `WeekScheduleTest`.
- Raportarea s-a mutat de pe hartă pe ecranul de detalii. XP pentru local deschis se dă la deschiderea detaliilor. Reclama din aplicație (dacă e pornită) poate apărea la ieșirea de pe ecranul de detalii, nu la ieșirea de pe hartă.
- Testat pe emulator: deschidere din listă și din favorite, favorit pornit și oprit, harta mare, înapoi hartă, detalii, listă. 59 de teste unitare trec, fără erori în logcat.

## Profil curățat (11.12.2026), intră în 1.4
- Cardul cu progresul rangului e acum deasupra comutatorului de reclame.
- „Cum câștigi XP” arată doar acțiunile și punctele, fără detaliile cu limite; dedesubt un singur rând: „Unele au o limită pe zi.” Limitele rămân în cod, neschimbate.
- Lista rangurilor nu se mai afișează, iar textul de progres spune „până la rangul următor”, fără numele lui.

## Conturi: ce trebuie făcut în Firebase înainte de cod
- În `google-services.json` nu există încă niciun client OAuth, deci autentificarea Google nu e pornită în proiect.
- Pași (gratuiți, pe Spark): Authentication, pornit furnizorul Google; adăugate amprentele SHA-1 ale cheii de debug, ale cheii de upload și ale cheii de semnare Play (din Play Console, App integrity); descărcat noul `google-services.json`.
- Fără cont: se pot citi recenziile și clasamentul, dar nu se poate scrie recenzie, răspuns sau raportare.

## Conturi, pasul 1: conectare cu Google (11.12.2026, în lucru)
- Firebase (aprobat de utilizator): Authentication pornit, furnizorul Google activat (nume public „Shaorma Finder”, email de suport cel al contului). Amprentele SHA-1: cheia de upload și cheia de semnare Play erau deja adăugate; s-a adăugat cheia de debug. Noul `app/google-services.json` are clientul web și cele trei amprente (copia veche e în scratchpad).
- Cod: `auth/AccountManager.kt` (Credential Manager + Firebase Auth: conectare, deconectare, ștergerea contului cu reconectare dacă Google o cere) și cardul „Cont” din Profil. La prima conectare, numele implicit „Utilizatorule” devine numele contului Google; un nume ales rămâne. Dacă nu ai pus poză în aplicație, apare poza contului Google.
- Testat pe emulator: cardul apare, butonul deschide fereastra Google, anularea nu strică nimic, fără erori. Conectarea completă nu s-a putut testa: emulatorul nu are cont Google, iar parola o introduce doar utilizatorul.
- Încă nimic salvat în baza de date. Urmează XP în cloud (`users/{uid}`) cu reguli de securitate, apoi pagina web pentru ștergerea contului.
- Testat cu contul utilizatorului pe emulator: conectare, nume și poză din Google, deconectare, reconectare din lista de conturi. „Șterge contul” nu s-a testat pe contul real.

## Conturi, pasul 2: XP în cloud (11.12.2026, FĂCUT, reguli publicate)
- `users/{uid}`: nume (max 20, scurtat la cuvânt întreg), poza Google, oraș, XP, `updatedAt`. Fără email. Cod: `auth/CloudProfile.kt`, `domain/CloudXp.kt` (3 teste în `CloudXpTest`).
- Sincronizare: la pornire și la conectare (forțat), apoi la câștig de XP cel mult o dată pe minut. Dacă în cont e mai mult XP decât pe telefon (reinstalare), se recuperează. Online XP crește cel mult 300 la o scriere; diferența se trimite la scrierile următoare.
- Ștergerea contului șterge întâi `users/{uid}`, apoi contul.
- Reguli noi în `docs/firebase-rules/rules-1.4.json`; regulile de acum salvate în `docs/firebase-rules/rules-2026-12-11-inainte.json`. Diferența: doar nodul `users` (citire publică pentru clasament; scriere doar de proprietar; XP doar crește, max 300 la o scriere, max o creștere la 10 secunde; câmpuri validate; nimic în plus).
- Până la publicarea regulilor, scrierea e refuzată („Permission denied”), aplicația merge normal. Verificat pe emulator.
- Regulile din `docs/firebase-rules/rules-1.4.json` au fost publicate în producție (11.12.2026, cu acordul utilizatorului). Verificat din afară: `users` se citește, `Cities` neschimbat, alte noduri închise.
- Testat pe emulator cu contul real: profilul s-a creat (52 XP, oraș Iași, poză Google), apoi creșterea la 54 XP a fost acceptată de reguli. Fără erori.

## Clasament (11.12.2026, FĂCUT)
- XP-ul câștigat fără internet rămâne pe telefon și se trimite la prima sincronizare: la pornire, la revenirea internetului (nou) sau la următorul XP câștigat. Online crește cu cel mult 300 la o scriere, deci un salt mare se recuperează în câțiva pași.
- Card „Clasament” în Profil, sub „Cont”: „Orașul meu” (implicit) și „Toată țara”, primii 10 cu „Vezi toți” până la 50; poză, nume, rang, XP; rândul tău evidențiat cu „(tu)”. Rangurile mai mari decât al tău apar „???”, ca să rămână surpriză. Fără cont: se vede clasamentul și mesajul „Conectează-te ca să apari în clasament”.
- Cod: `domain/Leaderboard.kt` (5 teste în `LeaderboardTest`), `auth/LeaderboardRepository.kt`, cardul din `ProfileScreen.kt`. 67 de teste trec.
- „Toată țara” testat pe emulator (locul 1, 59 XP, poza Google). Indexul `city` publicat în producție (`.indexOn: ["xp", "city"]`, cu acordul utilizatorului).
- Bug găsit la test: sincronizarea de la pornire trimitea orașul gol (locația nu era încă știută) și îl ștergea din profil. Reparat: orașul necunoscut nu se mai trimite, iar profilul se sincronizează din nou când orașul devine cunoscut sau se schimbă. Verificat: profilul are `city: Iași`, „Orașul meu” arată locul 1.

## Pagini web, politica și Data safety pentru conturi (11.12.2026, FĂCUT)
- Pagina de ștergere a contului: `https://shaorma-finder.web.app/sterge-cont.html` (fișier `hosting/public/sterge-cont.html`). Doi pași: din aplicație (Profil, Cont, Șterge contul) sau pe email, cu ce se șterge și ce nu.
- Politica de confidențialitate mutată pe site: `https://shaorma-finder.web.app/confidentialitate.html` (textul sursă în `docs/politica-confidentialitate-1.4.txt`). Documentul Google vechi nu putea fi editat din conturile din Chrome (denisdumitriu95, todiras64), probabil e pe dumitriudenisgabriel. Politica nouă descrie contul, clasamentul și reclamele AdMob (lipseau din cea veche).
- Linkul din aplicație (Suport) duce acum la pagina nouă. Pagina principală a site-ului are linkuri spre ambele.
- Play Console: URL-ul politicii schimbat pe pagina nouă. Data safety: cont prin OAuth, link de ștergere, tipuri noi Name, Email address, User IDs (colectate, opționale, App functionality și Account management). Salvate, NETRIMISE la review: pleacă odată cu 1.4.
- Documentele Google (politica și termenii) actualizate de utilizator pe 11.12.2026 cu textele din `docs/politica-confidentialitate-1.4.txt` și `docs/termeni-1.4.txt` (termenii au acum cont, clasament, reclame). Verificat public: ambele au data 11 decembrie 2026.

## Verificare înainte de 1.4: clasament limitat și reguli mai stricte (11.12.2026, FĂCUT)
- Problemă găsită: „Orașul meu” descărca toți utilizatorii din oraș, iar `users` putea fi descărcat integral de oricine. Pe Spark nu se plătește nimic, dar la depășirea celor 10 GB pe lună baza de date se oprește până luna următoare.
- Reparat: nod nou `leaderboard/{oraș}/{uid} = XP`, scris în aceeași operație cu profilul (`CloudProfile.sync`), mutat la schimbarea orașului și șters odată cu contul. „Orașul meu” citește primii 50 de aici, apoi profilurile lor. `Leaderboard.cityKey` refuză orașele cu caractere interzise în chei (toate cele 17 sunt valide). 68 de teste.
- Reguli publicate (backup înainte: `docs/firebase-rules/rules-2026-12-11-publicat-users.json`): `users` se citește doar ca interogare după XP cu cel mult 50, profilul unui singur uid e public, `leaderboard/{oraș}` doar ordonat după valoare cu cel mult 50; scrierea în clasament e permisă doar dacă XP-ul și orașul sunt egale cu cele din profil.
- Verificat din afară: lista completă și interogarea de 500 refuzate, primii 50 merg. Pe emulator: ambele taburi merg, fără erori.
- Rândurile din clasament folosesc `R.drawable.profile` (imaginea implicită din aplicație) pentru cei fără poză Google.
- Acceptat de utilizator: trișatul poate fi doar frânat (300 XP la 10 secunde), numele nu sunt moderate automat.

## Versiunea 1.4.0 pregătită (11.12.2026)
- `versionCode 7`, `versionName "1.4.0"`. Regulă ProGuard pentru Credential Manager adăugată în `app/proguard-rules.pro`.
- Build release semnat testat pe emulator (dezinstalat debug, instalat release): conectarea cu Google merge, XP-ul revine din cont după reinstalare (5 local, 59 în cont, rezultat 59), numele scurtat „Dumitriu Denis”, clasament oraș și țară, listă, filtru, ecranul localului, roata. Fără erori.
- Textul din cardul Cont nu mai pomenește recenziile (vin în 1.5).
- `app/build/outputs/bundle/release/app-release.aab` gata de încărcat. Textele Play în `docs/play-1.4.0.md`, așteaptă confirmarea utilizatorului.
- Planul complet pentru 1.5 (recenzii): `docs/plan-1.5.md`.
- 11.12.2026: trimis la review în Play Console (4 schimbări): versiunea 7 (1.4.0) în Production cu lansare completă, descrierea completă nouă, URL-ul politicii (`https://shaorma-finder.web.app/confidentialitate.html`) și Data safety. Fișierul .aab (11,5 MB) a fost încărcat de utilizator, fiind peste limita de 10 MB a încărcării din browser. Singurul avertisment: lipsesc simbolurile de depanare pentru codul nativ (nu blochează). Dispozitive acceptate neschimbate. Publicarea gestionată e oprită, deci versiunea iese singură după aprobare.
- 11.12.2026: AdMob a verificat aplicația („You've successfully verified Shaorma Finder (Android)”, deci `app-ads.txt` e citit). Urmează review-ul AdMob, cu răspuns pe email. Cerința de CMP certificat e deja acoperită: UMP SDK e în aplicație (`utils/RewardedAds.kt`), iar mesajul GDPR e publicat în AdMob din 10.12.
- 11.12.2026: AdMob a aprobat aplicația („approved and is ready to show ads”); limitele de afișare din timpul review-ului au fost ridicate. Versiunile publicate folosesc deja ID-urile reale, deci reclamele apar normal la cine le pornește (Profil) sau apasă reclama din Suport. Politicile AdMob trebuie respectate în continuare; problemele vin pe email și în Policy center.

## Clasament: rândul tău live și listă derulabilă (14.12.2026, pentru 1.5)

- Bug: după ce îți schimbai numele sau poza, în clasament rămâneau cele vechi până la următoarea citire din Firebase. Acum rândul tău se construiește din datele de pe telefon (nume, poză, XP), deci se schimbă imediat, fără nicio citire în plus. Numele se scrie oricum în cont la salvare. Poza aleasă din galerie rămâne doar pe telefon (ceilalți văd poza Google sau imaginea implicită): încărcarea pozelor ar cere Cloud Storage, care pe proiectele noi cere planul Blaze.
- Clasamentul are înălțime fixă (cam 7 rânduri) și se derulează în interior; cardul de profil nu se mai lungește. La deschidere lista pornește la tine: 3 jucători deasupra, tu, 3 dedesubt. Poți derula până la primul loc și, în jos, până la ultimul: paginile de câte 50 se citesc pe rând, doar când ajungi aproape de capăt. Butonul „Arată-mă pe mine (locul N)” te readuce la rândul tău.
- Dacă nu ești în primii 50, se mai citesc pagini până te găsim (cel mult 10, adică 500 de locuri). Regulile Firebase nu s-au schimbat: fiecare interogare are tot cel mult 50 de rânduri (`endAt(xp, uid)` + `limitToLast(50)`).
- Ordinea la egalitate de XP e acum după uid (ordinea din Firebase), ca paginile să se lege fără goluri.
- Cod: `domain/Leaderboard.kt` (`merge`, `withMe`, `firstShown`), `auth/LeaderboardRepository.kt` (`page`), `ProfileScreen.kt` (`LeaderboardCard`). 4 teste noi, 72 în total.
- Testat pe emulator (release): redenumire vizibilă imediat în rând și salvată în cont; cu o versiune temporară cu pagini de 2 și 3 rânduri vizibile: paginile se leagă corect până la ultimul loc, în ambele taburi, iar butonul te readuce la rândul tău. 0 erori FATAL.
- Poza din colțul ecranului Acasă (`Topbar.kt`) folosește acum aceeași ordine ca Profilul: poza aleasă în aplicație, apoi poza contului Google, apoi imaginea implicită. Înainte arăta imaginea implicită chiar dacă erai conectat cu poză Google. Verificat pe emulator.

## Reparații de bug-uri (14.12.2026, după analiza codului)

Șase bug-uri găsite la analiza codului, reparate pe rând. 90 de teste unitare trec (11 noi). Nimic scris direct în Firebase, nimic comis.

1. Programul trecut de miezul nopții (`domain/OpeningHours.kt`, `statusFor` + `statusFromOpening`). Din programul de azi contează doar partea de la deschidere până la închidere; dimineața de după miezul nopții vine numai din programul de ieri. Exemplu: Papa Bun (Arad), joi 12:00 - 22:00, vineri 12:00 - 01:00: vineri la 00:30 arăta „Se închide curând”, acum „Închis acum”. Afecta 73 de localuri. `statusAt` a rămas neschimbat. Localurile doar cu `Hours` se comportă ca înainte. 5 teste noi în `OpeningHoursTest`. Pe emulator (ora schimbată): vineri 00:30 închis, sâmbătă 00:25 deschis, 00:45 „Se închide curând”, 01:05 închis.
2. „Șterge contul” putea șterge alt cont (`auth/AccountManager.kt`). Dacă conectarea nu e din ultimele 4 minute, se confirmă întâi identitatea cu `reauthenticate` pe utilizatorul curent (nu o conectare nouă), înainte de ștergerea profilului online. Dacă se alege alt cont Google, Firebase refuză: nu se șterge nimic și apare mesajul „Alege același cont Google ca să-l ștergi.” Mesaje separate pentru anulare și eroare (`ProfileScreen.kt`). `CloudProfile.delete` neschimbat. Testat pe emulator cu contul conectat, cu acordul utilizatorului: cu conectarea veche apare alegerea contului; Înapoi dă „Ștergerea a fost anulată” și profilul rămâne în Firebase; alegerea aceluiași cont dă „Contul a fost șters”, `users/{uid}` și intrarea din clasamentul Iașului dispar, XP-ul de pe telefon rămâne. Imediat după o conectare nouă, ștergerea merge direct, fără alegerea contului. La final contul a fost conectat din nou (uid nou, 124 XP în clasamentul Iașului). Netestat: alegerea altui cont, pentru că pe emulator e un singur cont Google.
3. Orașul din clasament urma orașul răsfoit (`Cities.profileCity`, `DashboardViewModel.profileCity`, cardul Clasament din `ProfileScreen.kt`). Orașul profilului e acum orașul în care ești (cel mult 50 km de centru); fără locație, orașul ales explicit; la „Lângă mine” departe de orașe, orașul cel mai apropiat; altfel se păstrează cel salvat. 3 teste noi în `CitiesTest`. Pe emulator, cu locația în Iași și Clujul ales: nicio sincronizare nouă, contul a rămas în `leaderboard/Iași` (verificat prin citire publică). Observație: în timpul testului 1 (build fără reparația 3) alegerea Aradului a mutat profilul real în Arad; build-ul nou l-a readus în Iași.
4. Nordul Bucureștiului apărea ca Ilfov (`Cities.nearestCityInfo`, lista `ENCLAVES`). Dacă cel mai apropiat e Ilfov, dar utilizatorul e la cel mult 11 km de centrul Bucureștiului, se alege București. Datele din Firebase nu s-au schimbat. 3 teste noi (Piața Victoriei, Herăstrău, Băneasa dau București; Otopeni dă Ilfov; Iași și Ploiești neschimbate). Pe emulator: Herăstrău „Lângă mine · București”, Otopeni „Lângă mine · Ilfov”.
5. Roata descărca pozele tuturor candidaților (`RandomRecommenderScreen.kt`). Acum se preîncarcă cel mult 15, alese la întâmplare. Pe emulator, la „Toate orașele”: deschiderea roții a adăugat exact 15 poze în cache (8 erau de pe ecranul principal); învârtirea merge.
6. „Reîncearcă” la subcategorii nu făcea nimic (`ResultList.kt`). Eroarea nu mai e setată în timpul desenării; un contor de reîncercare e în cheia lui `remember` de lângă `loadSubCategory`. Fără internet, subcategoriile vin din baza locală, deci eroarea nu apare. Testat cu o eroare forțată temporar la prima citire (scoasă după test): apare ecranul de eroare, „Reîncearcă” afișează lista.

Rămâne: la punctul 2, cazul în care se alege alt cont Google (trebuie un al doilea cont pe emulator).
