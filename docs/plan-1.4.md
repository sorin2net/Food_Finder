# Plan versiunea 1.4 (cercetare, 11.12.2026)

Totul rămâne pe planul gratuit Spark. Nimic nu se lansează până nu e testat pe emulator și pe telefon.

## Ce oferă gratuit Firebase (Spark) și ce înseamnă pentru noi
- Realtime Database: 1 GB date stocate, 10 GB descărcate pe lună, 100 de conexiuni simultane. Limita de 100 contează cel mai mult: fiecare aplicație deschisă ține o conexiune. Soluție: aplicația se deconectează de la baza de date când trece în fundal și se reconectează la revenire.
- Authentication cu cont Google: gratuit pe Spark. Doar autentificarea prin SMS costă, nu o folosim.
- Cloud Functions: nu există pe Spark. Deci tot ce înseamnă moderare și protecție se face prin reguli de securitate în baza de date și printr-un cont de admin în aplicație.
- Cloud Storage: proiectele noi pe Spark nu mai primesc bucket gratuit. Nu îl folosim.
- Hosting: gratuit (îl folosim deja pentru app-ads.txt). Pe el punem pagina web pentru ștergerea contului, cerută de Google Play.

## Poza de profil
- Recomandat: poza contului Google (adresa ei vine odată cu autentificarea). Zero costuri, zero spațiu, nimic de moderat.
- Alternativă: avatare predefinite (câteva desene în aplicație), pentru cine nu vrea poza Google.
- Nu recomandăm încărcare de poze proprii: Cloudinary gratuit (25 de credite pe lună) ar cere o cheie de încărcare deschisă în aplicație, pe care oricine o poate folosi abuziv, iar pozele ar trebui moderate.

## Pașii, în ordine (fiecare testat separat)
1. 4a Ecran de detalii pentru local: poză mare, program pe toată săptămâna, preț, etichete, livrare, butoane Sună, Navighează, Site, Favorit. Nu cere server, folosește datele existente. Aici vor intra apoi recenziile.
2. Conturi: autentificare cu Google prin Credential Manager (metoda recomandată acum de Google), ecran de profil cu nume și poză, deconectare, ștergerea contului din aplicație și de pe web, actualizare Data safety și politica de confidențialitate.
3. XP în cloud: `users/{uid}` cu nume, poză, XP, oraș. Regulile permit fiecăruia să scrie doar la el, iar XP poate doar să crească, cu un plafon pe scriere, ca să nu poată fi trișat ușor.
4. Recenzii: stele 1-5, text, răspunsuri, data și ora, rangul autorului; media afișată la local. Reguli: o recenzie pe local de utilizator, cel mult o scriere pe minut, lungime limitată. Raportare (`reports/`), ascundere și blocare de către admin (`admins/{uid}`).
5. Clasament în Profil: „Orașul meu” (implicit) și „Toată țara”, primii 50 după XP.

## Propunere de împărțire
- 1.4: bug-urile reparate, ecranul de detalii, conturi și XP în cloud. Se poate lansa repede și stabil.
- 1.5: recenzii cu moderare și clasament. Au nevoie de reguli de securitate atent testate și de declarații noi în Play (conținut generat de utilizatori).
