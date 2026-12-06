# Structura datelor în Firebase (Realtime Database)

Din **v1.2** aplicația descarcă localurile **pe orașe**: nodul `Cities` (lista de orașe) și `StoresByCity/<oras>` (localurile unui oraș).
Se descarcă doar orașul activ ("Lângă mine" = orașul cu centrul cel mai apropiat, la cel mult 50 km, sau orașul ales).
"Toate orașele" le descarcă pe toate. Datele de pe telefon se actualizează automat cel târziu la 6 ore, separat pentru fiecare oraș.

Nodul vechi `Stores` (doar Iași) rămâne pentru utilizatorii cu v1.1.0. Dacă nodul `Cities` lipsește, și v1.2 folosește `Stores`.
Alte noduri citite: `Category`, `SubCategory`, `Banners`.

## `Cities` - lista de orașe

Cheia este slug-ul orașului (litere mici, fără diacritice, cu `-` în loc de spațiu) și trebuie să fie identică cu cheia din `StoresByCity`.

```json
"Cities": {
  "iasi": { "Name": "Iași", "Latitude": 47.1585, "Longitude": 27.6014, "Count": 76 },
  "bucuresti": { "Name": "București", "Latitude": 44.4268, "Longitude": 26.1025, "Count": 250 }
}
```

| Câmp | Note |
|---|---|
| `Name` | numele afișat, identic cu `City` din localuri |
| `Latitude`, `Longitude` | centrul orașului (pentru "Lângă mine") |
| `Count` | câte localuri are orașul (apare în lista de orașe). Se actualizează la fiecare import |

## `StoresByCity/<oras>` - localurile unui oraș

Fiecare oraș are nodul lui, cu localurile în același format ca mai jos. La un import pe un oraș se înlocuiește doar acel oraș.


## Formatul unui local (în `StoresByCity/<oras>` și în nodul vechi `Stores`)

Cheia fiecărui local trebuie să fie **unică în toate orașele și să nu se schimbe niciodată** (favoritele utilizatorilor sunt
salvate după ea). Recomandare pentru localurile noi: `oras_nume_strada`, de ex. `bucuresti_shaormitza_foisorului`.
Localurile existente (`store_01` … `store_62`) rămân cu cheile actuale.

```json
"bucuresti_shaormitza_foisorului": {
  "Title": "Shaormitza Foișorului",
  "City": "București",
  "Address": "Strada Foișorului 8a, Vitan, București",
  "ShortAddress": "Foișorului 8a",
  "Latitude": 44.4165,
  "Longitude": 26.1342,
  "Call": "0771428665",
  "Activity": "Takeaway . Delivery",
  "Hours": "Non-stop",
  "Schedule": { "mon": "10:00 - 22:00", "sat": "12:00 - 03:00", "sun": "închis" },
  "CategoryId": [0, 2, 4],
  "Tags": ["Pui", "Vită"],
  "IsPopular": false,
  "ImagePath": "https://res.cloudinary.com/djf4ihze4/image/upload/....png",
  "AvgPrice": 38,
  "PriceLabel": "Shaorma mare de pui",
  "Website": "https://shaormitza.ro",
  "Delivery": {
    "wolt": "https://wolt.com/ro/rou/bucharest/restaurant/...",
    "glovo": "https://glovoapp.com/ro/ro/bucuresti/...",
    "bolt": "https://food.bolt.eu/..."
  },
  "Id": 0
}
```

| Câmp | Obligatoriu | Note |
|---|---|---|
| `Title`, `Address`, `Latitude`, `Longitude`, `CategoryId` | **da** | fără ele localul e ignorat |
| `City` | recomandat | scris **identic** la toate localurile din oraș („București”, nu „Bucuresti”). Dacă lipsește, se ia ultima parte din `Address` |
| `Hours` | recomandat | programul zilnic: `10 am - 10 pm`, `10:00 - 22:00`, `Non-stop`. Merge și după miezul nopții: `10 am - 3 am` |
| `Schedule` | opțional | doar dacă programul diferă pe zile. Chei: `mon tue wed thu fri sat sun` (sau `default`), valori ca la `Hours` sau `închis`. Zilele lipsă folosesc `Hours` |
| `Delivery` | opțional | chei cunoscute: `wolt`, `glovo`, `bolt`, `tazz`. Valoarea trebuie să înceapă cu `http` |
| `AvgPrice` | opțional | prețul din local al produsului de referință, în lei (număr întreg). Folosit și la "Sortează după: Preț" |
| `PriceLabel` | opțional | ce produs are prețul: "Shaorma mare de pui", "Gyros de pui" etc. Gol = "Shaorma" |
| `Website` | opțional | link complet |
| `CategoryId` | da | `0` = Tot (pune-l mereu), `1` Restaurante, `2` Servicii rapide, `3` Tradiționale, `4` Deschis târziu, `5` Gourmet |
| `Tags` | opțional | exact ca numele subcategoriilor: `Pui`, `Vită`, `Gyros`, `Doner`, `Kebab`, `Falafel` |

Câmpurile opționale noi sunt înțelese de aplicație începând cu **v1.1.0**; versiunile vechi le ignoră.
Din **v1.2** câmpurile `Rating`, `RatingCount`, `RatingSource` nu mai sunt folosite (sortarea după rating a fost scoasă); nu le mai adăugăm.

## `Category`, `SubCategory`, `Banners`
Rămân la fel. Se descarcă împreună cu localurile (o dată la 6 ore).

## Reguli de citire
Regulile Firebase trebuie să permită citirea publică pe `Cities` și `StoresByCity` (pe lângă `Stores`, `Category`, `SubCategory`, `Banners`). Scrierea rămâne interzisă din aplicație.

## Limite plan gratuit (Spark)
- 10 GB descărcați / lună. Un oraș mediu (~50 localuri) ≈ 35 KB. La ~2000 de localuri, o descărcare completă ≈ 1,4 MB.
- Din v1.2 fiecare utilizator descarcă de regulă doar orașul lui, deci consumul crește cu numărul de utilizatori, nu cu numărul de orașe.
- Consumul se vede în Firebase, la Realtime Database, pagina Usage.
- La depășire, pe Spark serviciul se oprește temporar; **nu se facturează nimic**.
