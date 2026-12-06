# Shaorma Finder v1.1.0: tot ce trebuie pus, si unde

Fisierul de urcat in Play:
`F:\Shaorma_Finder\Sharoma_finder\app\build\outputs\bundle\release\app-release.aab`
(versiunea 1.1.0, versionCode 4, semnat cu cheia de upload key0)

Ordinea recomandata:
1. Politica de confidentialitate (Google Docs)
2. Termeni si conditii (Google Docs)
3. Data safety (Play Console)
4. Descrierea din magazin (Play Console)
5. Release nou cu fisierul .aab (Play Console)
6. Statutul de comerciant (Play Console)

---

## 1. Politica de confidentialitate

Unde: deschide documentul de mai jos cu contul Google care il detine, selecteaza tot (Ctrl+A), sterge si lipeste textul.
https://docs.google.com/document/d/1YbqtiGqcBa-IwRyncbLYT7Z6PJ87KaGWQfGyLd4a_J4/edit

Linkul ramane acelasi, deci nu trebuie schimbat nimic in aplicatie sau in Play Console.

```
Politica de confidentialitate Shaorma Finder

Ultima actualizare: 6 decembrie 2026

Shaorma Finder ("Aplicatia") este dezvoltata de Dumitriu Denis ("noi") si este oferita gratuit. Aplicatia te ajuta sa gasesti shaormerii, kebaburi si localuri cu gyros in apropiere. Aceasta politica explica ce date sunt folosite si cum.

1. Date care raman doar pe telefonul tau

Urmatoarele date sunt salvate doar in memoria Aplicatiei de pe dispozitivul tau. Nu ajung la noi si nu sunt trimise altor persoane:
- Locatia ta, folosita pentru a calcula distanta pana la localuri, pentru a le ordona dupa apropiere si pentru a detecta orasul in care te afli.
- Numele si poza de profil pe care le alegi in Aplicatie.
- Localurile favorite, punctele XP si preferintele tale (de exemplu orasul ales).

Aceste date se sterg cand stergi datele Aplicatiei sau o dezinstalezi.

2. Date colectate automat

Pentru a intelege cum este folosita Aplicatia si pentru a repara erorile, folosim servicii furnizate de Google:
- Google Analytics for Firebase: interactiunile cu Aplicatia (de exemplu ce local a fost deschis), un identificator al instalarii, modelul dispozitivului, versiunea Android si o locatie aproximativa (tara sau orasul), dedusa de Google din adresa IP.
- Firebase Crashlytics: rapoarte despre blocari si erori, impreuna cu informatii tehnice despre dispozitiv.

Aceste date nu includ numele, poza sau locatia exacta. Nu le folosim pentru reclame si nu le vindem.

3. Servicii si linkuri externe

Aplicatia foloseste Google Maps pentru afisarea hartii si Google Play pentru actualizari si recenzii.
Butoanele care deschid Google Maps, platformele de livrare (de exemplu Wolt, Glovo, Bolt Food), site-urile localurilor sau aplicatia de telefon te duc catre servicii ale altor companii, care au propriile politici de confidentialitate.

Politica Google: https://policies.google.com/privacy
Confidentialitate Firebase: https://firebase.google.com/support/privacy

4. Permisiuni

- Locatie (optionala): pentru distante si pentru detectarea orasului. Aplicatia functioneaza si fara aceasta permisiune.
- Internet: pentru a descarca lista de localuri, imaginile si harta.

5. Pastrarea si stergerea datelor

Datele colectate automat sunt pastrate de Google conform setarilor Firebase, apoi sunt sterse automat. Poti cere oricand stergerea lor scriind la adresa de mai jos.

6. Copii

Aplicatia nu se adreseaza copiilor sub 13 ani si nu colecteaza intentionat date de la acestia.

7. Modificari

Putem actualiza aceasta politica. Data ultimei actualizari este afisata la inceputul documentului.

8. Contact

Pentru orice intrebare despre datele tale: dumitriudenisgabriel@gmail.com
```

---

## 2. Termeni si conditii

Unde: acelasi lucru, in documentul:
https://docs.google.com/document/d/1Vi7UO31JB-qnZt6K9qWIDp2WhDS-BIMcRFDzU-8cGMY/edit

```
Termeni si conditii Shaorma Finder

Ultima actualizare: 6 decembrie 2026

Prin descarcarea si folosirea aplicatiei Shaorma Finder ("Aplicatia"), dezvoltata de Dumitriu Denis, esti de acord cu acesti termeni.

1. Serviciul

Aplicatia este gratuita si te ajuta sa gasesti localuri care servesc shaorma, kebab, gyros si preparate similare. Aplicatia este oferita "asa cum este", fara garantii.

2. Informatiile despre localuri

Programul, preturile, adresele, numerele de telefon si linkurile catre platformele de livrare sunt informative. Le actualizam periodic, insa ele pot fi schimbate de localuri fara sa fim anuntati. Inainte de a te deplasa sau de a comanda, iti recomandam sa verifici informatiile direct cu localul. Statusul "Deschis acum" este calculat pe baza programului cunoscut si poate fi diferit de situatia reala.

Nu suntem afiliati cu localurile prezentate si nici cu platformele de livrare (de exemplu Wolt, Glovo, Bolt Food). Comenzile, platile si livrarile se fac direct prin acestea, in conditiile lor. Numele si marcile acestora apartin proprietarilor lor.

3. Navigare

Traseele sunt oferite prin Google Maps. Respecta intotdeauna regulile de circulatie si nu folosi telefonul in mod nesigur in timp ce conduci sau mergi.

4. Folosirea corecta

Esti de acord sa nu folosesti Aplicatia in scopuri ilegale si sa nu incerci sa perturbi functionarea ei sau a serviciilor pe care le foloseste.

5. Proprietate intelectuala

Numele Shaorma Finder, designul, iconita si bannerul Aplicatiei apartin dezvoltatorului si autorilor lor. Imaginile si siglele localurilor apartin proprietarilor lor.

6. Internet si costuri

Unele functii au nevoie de conexiune la internet. Eventualele costuri de date mobile sau roaming sunt stabilite de operatorul tau.

7. Limitarea raspunderii

In limitele permise de lege, nu raspundem pentru pierderi rezultate din folosirea informatiilor din Aplicatie, din indisponibilitatea temporara a acesteia sau din serviciile oferite de terti.

8. Modificari

Putem actualiza Aplicatia si acesti termeni. Data ultimei actualizari este afisata la inceputul documentului. Continuarea folosirii Aplicatiei inseamna acceptarea versiunii noi.

9. Contact

dumitriudenisgabriel@gmail.com
```

---

## 3. Data safety

Unde: Play Console, aplicatia Shaorma Finder, meniul din stanga Policy and programs, apoi App content, apoi Data safety, butonul Manage (sau Start).
Mergi cu Next pana la pasul "Data types" si modifica asa:

| Categorie in formular | Ce bifezi |
|---|---|
| Location, Approximate location | DA (Analytics deduce orasul din IP) |
| Location, Precise location | NU (debifeaza) |
| Photos and videos, Photos | NU (debifeaza) |
| App activity, App interactions | DA |
| App activity, In-app search history | NU (debifeaza) |
| App info and performance, Crash logs | DA |
| App info and performance, Diagnostics | DA |
| Device or other IDs | DA |

Pentru fiecare tip bifat, la intrebarile din pasul urmator:
- Collected: da. Shared: nu.
- Is this data processed ephemerally: nu.
- Is collection required or optional: Required (Analytics si Crashlytics ruleaza automat).
- Why is this data collected: Analytics (si App functionality la Crash logs si Diagnostics).

La pasul "Data collection and security":
- Is all of the user data collected by your app encrypted in transit: Yes.
- Do you provide a way for users to request that their data is deleted: Yes, prin email (dumitriudenisgabriel@gmail.com).

La final: Save, apoi Submit.

---

## 4. Descrierea din magazin

Unde: Play Console, meniul Grow users, apoi Store presence, apoi Main store listing (Listare principala in magazin).

Short description (max 80 caractere):

```
Shaormerii langa tine: vezi ce e deschis acum, harta, livrare si navigare.
```

Full description:

```
Ti-e pofta de o shaorma buna? Shaorma Finder iti arata instant shaormeriile, kebaburile si localurile cu gyros din jurul tau, si care dintre ele sunt deschise chiar acum.

DESCHIS ACUM
Fiecare local iti arata daca e deschis, daca se inchide curand sau daca e inchis. Un singur tap pe "Deschise acum" si vezi doar unde poti manca in acest moment, perfect si noaptea tarziu.

NAVIGARE SI LIVRARE
Apasa "Navigheaza" si Google Maps iti arata drumul pana la local. Poti suna localul, il poti trimite prietenilor sau poti comanda direct prin Wolt, Glovo sau Bolt Food, acolo unde localul este disponibil.

IN ORASUL TAU
Aplicatia detecteaza orasul in care te afli si iti arata localurile din apropiere, ordonate dupa distanta. Poti alege si alt oras. Acoperim Iasiul complet si adaugam constant orase noi din toata tara.

FILTRE PE GUSTUL TAU
Pui, vita, gyros, doner, kebab sau falafel. Restaurante, servicii rapide, traditionale, gourmet sau deschise tarziu. Sorteaza dupa distanta, pret sau rating si cauta dupa nume sau strada, cu sau fara diacritice.

ROATA INDECISULUI
Nu te poti hotari? Invarte roata si iti alegem noi un local deschis din apropiere.

FAVORITE SI PROFIL
Salveaza-ti locurile preferate, aduna XP si urca de la "La Dieta" pana la "Sultan".

Functioneaza si offline cu datele salvate. Fara cont si fara reclame.
```

---

## 5. Release nou

Unde: Play Console, meniul Test and release, apoi Production, butonul Create new release.

1. La "App bundles", apasa Upload si alege fisierul `app-release.aab` de mai sus.
2. Release name: `1.1.0`
3. Release notes, in casuta pentru limba romana (`<ro-RO>`):

```
Versiune noua, de 10 ori mai usoara si mai rapida!
- Vezi ce localuri sunt deschise acum
- Sorteaza dupa distanta, pret sau rating
- Navigheaza, suna sau trimite un local dintr-o atingere
- Comanda prin Wolt, Glovo sau Bolt Food
- Alege orasul: pregatit pentru toata tara
- Roata alege doar localuri deschise din apropiere
- Nume si poza de profil gratuite
- Cautare fara diacritice, baterie mai buna si reparatii
```

4. Next, verifica avertismentele (cele galbene nu blocheaza), apoi Save si Send for review.
5. Optional, la Rollout: poti incepe cu 20% din utilizatori si cresti la 100% dupa o zi fara probleme.

---

## 6. Statutul de comerciant (trader status)

Unde: bannerul albastru de sus din Play Console, "Declare your trader status", apoi View details.
Pentru o aplicatie gratuita, fara reclame si fara venituri, raspunsul uzual este "I am not a trader" (nu sunt comerciant). Decizia este a ta; daca vei castiga bani din aplicatie in viitor, declaratia se poate schimba.

---

## Dupa publicare

Commit (le rulezi tu):

```
git add -A
git commit -m "v1.1.0: targetSdk 36, filtru oras, deschis acum, navigare, livrare, R8, reparatii"
git push
```
