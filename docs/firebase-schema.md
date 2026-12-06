# Structura datelor în Firebase (Realtime Database)

Aplicația citește 4 noduri: `Stores`, `Category`, `SubCategory`, `Banners`.
Datele de pe telefon se actualizează automat cel târziu la 6 ore.

## `Stores` - localurile

Cheia fiecărui local trebuie să fie **unică și să nu se schimbe niciodată** (favoritele utilizatorilor sunt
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
  "Rating": 4.7,
  "RatingCount": 812,
  "RatingSource": "Google",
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
| `AvgPrice` | opțional | prețul produsului de referință, în lei (număr întreg). Folosit și la "Sortează după: Preț" |
| `PriceLabel` | opțional | ce produs are prețul: "Shaorma mare de pui", "Gyros de pui" etc. Gol = "Shaorma" |
| `Rating` | opțional | nota publică, între 1.0 și 5.0. Folosită la "Sortează după: Rating" |
| `RatingCount` | opțional | numărul de recenzii din care vine nota (departajează notele egale) |
| `RatingSource` | opțional | de unde e nota: "Google", "Wolt", "Glovo", "Bolt Food" (apare lângă notă) |
| `Website` | opțional | link complet |
| `CategoryId` | da | `0` = Tot (pune-l mereu), `1` Restaurante, `2` Servicii rapide, `3` Tradiționale, `4` Deschis târziu, `5` Gourmet |
| `Tags` | opțional | exact ca numele subcategoriilor: `Pui`, `Vită`, `Gyros`, `Doner`, `Kebab`, `Falafel` |

Câmpurile opționale noi sunt înțelese de aplicație începând cu **v1.1.0**; versiunile vechi le ignoră.

## `Category`, `SubCategory`, `Banners`
Rămân la fel. Se descarcă împreună cu localurile (o dată la 6 ore).

## Limite plan gratuit (Spark)
- 10 GB descărcați / lună. Un oraș mediu (~50 localuri) ≈ 35 KB. La ~2000 de localuri, o descărcare completă ≈ 1,4 MB.
- Dacă ne apropiem de limită (Firebase → Realtime Database → Usage), următorul pas e încărcarea pe orașe.
- La depășire, pe Spark serviciul se oprește temporar; **nu se facturează nimic**.
