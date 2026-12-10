<div align="center">

# Shaorma Finder

[**Descarcă din Google Play**](https://play.google.com/store/apps/details?id=com.denis.shaormafinder)

**Shaorma Finder** este o aplicație Android care te ajută să găsești rapid o shaormerie bună în orașul tău: vezi ce e deschis acum, cât de departe e, cât costă și cum ajungi acolo.

<img src="screenshots/image.png" height="600" alt="Ecran principal"/>

</div>

## Despre proiect

Proiectul a început în noiembrie 2025 în Iași, ca exercițiu cu Google Maps și Firebase, și a devenit o aplicație publicată în Google Play. Acum acoperă 17 orașe și peste 1.000 de localuri:

Arad, Bacău, Brăila, Brașov, București, Cluj-Napoca, Constanța, Craiova, Galați, Iași, Ilfov, Oradea, Pitești, Ploiești, Sibiu, Târgu Mureș, Timișoara.

Aplicația nu are conturi de utilizator. Favoritele, XP-ul și profilul stau doar pe telefon.

## Funcționalități

### Orașe și descărcare pe oraș
- Aplicația alege singură orașul cel mai apropiat ("Lângă mine") sau îl alegi tu din listă, cu căutare.
- Se descarcă doar localurile orașului ales, iar datele se reîmprospătează cel mult o dată la 12 ore.
- Fără internet merge cu datele salvate; când revine conexiunea, se actualizează singură.

### Căutare, categorii și filtre
- Categorii: Tot, Restaurante, Servicii Rapide, Tradiționale, Deschis Târziu, Gourmet.
- Subcategorii: Pui, Vită, Gyros, Doner, Falafel și altele.
- Filtru "Deschise acum", sortare după distanță sau preț, căutare după nume.

<div align="center">
  <img src="screenshots/image3.png" height="600" alt="Căutare și filtre"/>
</div>

### Hartă și navigare
- Fiecare local are hartă, adresă, program, preț și opțiunile de servire (la masă, la pachet, livrare).
- Butoane pentru navigare și pentru aplicațiile de livrare.
- Buton "Raportează" pentru preț, program sau poză greșită.

<div align="center">
  <img src="screenshots/image4.png" height="600" alt="Hartă"/>
</div>

### Roata indecisului
Alege la întâmplare un local deschis. În orașul în care ești alege dintre cele mai apropiate; dacă alegi alt oraș, alege din tot orașul.

<div align="center">
  <img src="screenshots/image2.png" height="600" alt="Roata indecisului"/>
</div>

### Profil, XP și favorite
- XP pentru vizita zilnică, timpul în aplicație, localurile deschise, favorite noi, roată și reclama din Suport, fiecare cu limită pe zi.
- 10 ranguri, de la "La Dietă" la "Sultan"; profilul arată cât mai ai până la următorul și cum câștigi XP.
- Nume și poză de profil, lista de favorite.

<div align="center">
  <img src="screenshots/image6.png" height="500" alt="Profil"/>
  <img src="screenshots/image7.png" height="500" alt="Favorite"/>
</div>

### Suport
- "Lipsește o shaormerie?" și "Informație greșită?" trimit un email deja completat.
- "Ajută-mă gratuit": o reclamă cu recompensă (+25 XP), doar dacă vrei tu. Aplicația nu arată reclame forțate.
- Întrebări frecvente, contact, evaluare și distribuire.

## Tehnologii

- Kotlin, Jetpack Compose, Material 3
- Firebase Realtime Database (noduri `Cities`, `StoresByCity`, `Category`, `SubCategory`, `Banners`), Crashlytics, Analytics
- Room pentru datele salvate pe telefon
- Google Maps Compose și Location Services
- Coil pentru imagini
- Google Mobile Ads (reclamă cu recompensă) și User Messaging Platform (consimțământ GDPR)
- Play In-App Update și In-App Review
- R8 pentru micșorarea aplicației

## Rulare locală

1. Clonează repository-ul:
   ```bash
   git clone https://github.com/sorin2net/Food_Finder.git
   ```
2. Deschide proiectul în Android Studio (JDK 17).
3. Pune fișierul `google-services.json` al proiectului tău Firebase în `app/`.
4. În `local.properties` adaugă:
   ```properties
   MAPS_API_KEY=cheia_ta_google_maps
   # opțional, pentru reclame reale în release; fără ele butonul de reclamă nu apare
   ADMOB_APP_ID=ca-app-pub-...~...
   ADMOB_REWARDED_ID=ca-app-pub-.../...
   ```
   Versiunea debug folosește mereu reclamele de test Google.
5. Rulează pe emulator sau pe telefon (cu locația pornită). Testele: `./gradlew testDebugUnitTest`.

## Stadiu

- [x] Publicată în Google Play
- [x] 17 orașe, descărcare pe oraș
- [x] Hartă, filtre, sortare, deschis acum
- [x] XP și ranguri noi, roata pe orașul ales
- [x] Raportare informații greșite, FAQ
- [x] Reclamă cu recompensă, opțională
- [ ] Ecran de detalii pentru fiecare local
- [ ] Recenzii de la utilizatori

## Credite

Structura de început a pornit de la tutorialul [Food App](https://www.youtube.com/watch?v=-l-9n2DLyJg). Peste ea au fost construite orașele, harta, XP-ul, favoritele, căutarea, suportul și profilul.

---
Realizat în Iași de Dumitriu Denis.
