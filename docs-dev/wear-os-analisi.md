# CantaCard su Wear OS: analisi di fattibilità

**Riassunto (25/12/2026)**

1. **Si può fare, ma prima va fatta la prova in cassa** (sezione 7): da lì dipende tutto il resto.
2. Sul Galaxy Watch 4 i QR e gli EAN-8 rispettano le misure minime GS1. L'EAN-13 arriva all'87% del minimo: probabile, non certo.
3. I Code 128 vanno bene se corti (10-14 cifre) e sono dubbi a 20 cifre. Il Code 39 col codice fiscale è da escludere.
4. Dati: l'orologio li riceve dal telefono e **ne tiene una copia**, così in cassa funziona da solo, senza telefono né rete.
5. Canale consigliato: Data Layer di Google, solo nella variante `play`. Pesa **+119/135 KB** sull'APK del telefono (misurato).
6. Il prezzo del Data Layer: una libreria Play Services e dati che possono passare, cifrati end-to-end, dai server di Google.
7. L'alternativa senza Google (Bluetooth diretto, come fa Catima) pesa quasi zero, ma è più complessa e chiede un permesso in più.
8. App dell'orologio: modulo separato, stesso `applicationId`, stessa firma, circa 2 MB, pubblicata su un canale Wear OS del Play.
9. Tessere personali mai sull'orologio. Funzione spenta all'inizio. Informativa da modificare prima dell'uscita.
10. **Raccomandazione: fare solo la prova. Se l'EAN-13 non si legge in almeno metà delle casse, fermarsi.**

Come leggere il documento: **[misurato]** = provato in questa analisi; **[calcolato]** = ricavato da
dati ufficiali; **[non confermato]** = nessuna fonte ufficiale trovata, da verificare. I link sono stati
letti il 25/12/2026, salvo dove è scritto "solo dai risultati di ricerca".

---

## 1. L'orologio

| | 40 mm | 44 mm | Fonte |
|---|---|---|---|
| Schermo | tondo, 30,4 mm, 396×396 px | tondo, 34,6 mm, 450×450 px | [Samsung](https://news.samsung.com/global/galaxy-watch4-and-galaxy-watch4-classic-reshaping-the-smartwatch-experience) |
| Un pixel | 0,077 mm | 0,077 mm | [calcolato] |

La densità è la stessa (circa 330 punti per pollice): il 44 mm ha **più pixel**, non pixel più grandi.

**Sistema.** Il Watch 4 è uscito con Wear OS 3 (API 30). Dall'ottobre 2025 riceve One UI 8 Watch, cioè
Wear OS 6; i modelli LTE dall'inizio del 2026 (solo dai risultati di ricerca:
[SamMobile](https://www.sammobile.com/news/galaxy-watch-4-one-ui-8-watch-update-released-globally/),
[Android Headlines](https://www.androidheadlines.com/2026/02/samsung-galaxy-watch-4-lte-one-ui-8-update.html)).
[Wear OS 6 è Android 16, API 36](https://developer.android.com/training/wearables/versions/6/setup).
Le stesse fonti lo danno come ultimo aggiornamento importante: **[non confermato]** da Samsung.
La versione sul tuo si legge in Impostazioni → Info sull'orologio → Informazioni software.

**SDK consigliati**

- `minSdk 30`: copre ogni Watch 4, anche mai aggiornato. Google chiede di
  [provare le app da Wear OS 3 in su](https://developer.android.com/docs/quality-guidelines/wear-app-quality).
- `targetSdk 36`, come il telefono. Per le app Wear il Play chiede
  [almeno 35 dal 31/08/2026](https://support.google.com/googleplay/android-developer/answer/11926878).

**Luminosità.** `screenBrightness = 1f` è un'[API generale di Android](https://developer.android.com/reference/android/view/WindowManager.LayoutParams),
la stessa che usa oggi `ShowCardActivity`. **[non confermato]**: che il Watch 4 la rispetti fino al massimo,
e quanti nit raggiunga (non ho trovato un dato di Samsung). La prova lo chiarisce.

**Schermo acceso e ambient** ([documentazione](https://developer.android.com/training/wearables/always-on))

- Dopo un po' l'orologio passa in *ambient*: schermo scuro, al massimo il 15% dei pixel accesi secondo le
  linee guida. **Un codice a barre in ambient non è utilizzabile.**
- Si evita tenendo lo schermo acceso (`FLAG_KEEP_SCREEN_ON` o `keepScreenOn`). Google avvisa del consumo:
  va fatto **solo sulla schermata del codice e con un limite**, per esempio 2 minuti.
- Su Wear OS 6 un'app con `targetSdk 36` resta visibile anche in ambient. Lì conviene mostrare nome e
  numero, non il codice.

---

## 2. Leggibilità in cassa

### Come sono fatti i conti

Codici generati con ZXing 3.5.4 e le stesse opzioni di `BarcodeEncoder`, a pixel interi per modulo. Il
rettangolo del codice, **margini bianchi compresi**, deve stare nel cerchio: oltre il bordo c'è la cornice
nera, che lo scanner può scambiare per una barra. "Altezza" è la barra più alta possibile a quella larghezza.

Riferimenti:

- **GS1** ([General Specifications 26.0](https://ref.gs1.org/standards/genspecs/), tabelle 5-44 e 5-46), per
  prodotti stampati letti in cassa: EAN modulo minimo **0,264 mm**, ideale 0,330, altezza minima 18,28 mm
  (EAN-13) e 14,58 mm (EAN-8), margini 11+7 moduli (EAN-13) e 7+7 (EAN-8). QR modulo minimo **0,396 mm**,
  margine 4 moduli.
- GS1 scrive che **non esiste una fascia di misure per i dispositivi mobili** (sezione sulle dimensioni dei
  simboli): questi minimi sono un confronto, non una regola per gli schermi.
- **Uno scanner da cassa reale** ([Zebra DS9208](https://www.zebra.com/content/dam/zebra_dam/en/spec-sheets/ds9208-spec-sheet-en-us.pdf),
  che dichiara di leggere dai telefoni): UPC da 0,198 mm, Code 39 da 0,102 mm, QR da 0,191 mm.
- **[non confermato]**: i minimi ufficiali di Code 128 e Code 39 (norme ISO 15417 e 16388, a pagamento). Per
  il Code 128 uso il margine di 10 moduli e lo 0,264 mm degli EAN come confronto.

### Risultati [calcolato]

| Codice | Moduli | 40 mm: modulo / altezza | 44 mm: modulo / altezza | Giudizio |
|---|---|---|---|---|
| EAN-8 | 67 | 4 px = **0,31 mm** / 17,5 mm | 5 px = **0,38 mm** / 15,1 mm | Sì, nei minimi GS1 |
| EAN-13 | 95 | 3 px = **0,23 mm** / 15,7 mm | 3 px = **0,23 mm** / 22,8 mm | Probabile: 87% del minimo, sopra il limite Zebra |
| Code 128, 10 cifre | 90 | 3 px = 0,23 mm / 16,8 mm | 4 px = 0,31 mm / 7,3 mm | Probabile |
| Code 128, 14 cifre (OVS) | 112 | 2 px = **0,15 mm** / 22,7 mm | 3 px = 0,23 mm / 16,4 mm | 44 mm probabile, 40 mm dubbio |
| Code 128, 20 cifre | 145 | 2 px = 0,15 mm / 16,8 mm | 2 px = 0,15 mm / 23,5 mm | Dubbio |
| Code 128, 10 lettere e cifre | 145 | 2 px = 0,15 mm / 16,8 mm | 2 px = 0,15 mm / 23,5 mm | Dubbio |
| Code 128, 14 lettere e cifre | 189 | 1 px = 0,08 mm | 2 px = 0,15 mm / 12,8 mm | 40 mm no, 44 mm dubbio |
| Code 128, 20 lettere e cifre | 255 | 1 px = 0,08 mm | 1 px = 0,08 mm | **No** |
| Code 39, codice fiscale | 233 | 1 px = 0,08 mm | 1 px = 0,08 mm | **No**: sotto anche il limite Zebra |
| QR, 13-20 caratteri | 21 | 9 px = **0,69 mm** | 10 px = **0,77 mm** | Sì |
| QR, 60 caratteri | 33 | 6 px = 0,46 mm | 7 px = 0,54 mm | Sì |
| QR, 110 caratteri | 45 | 5 px = 0,38 mm | 6 px = 0,46 mm | 44 mm sì, 40 mm al limite |

"Lettere e cifre" è il caso peggiore: il Code 128 stringe a metà solo le cifre a coppie.

**Una via di mezzo.** Stringendo i margini si guadagna un pixel per modulo, ma restano barre basse:

- EAN-13 sul 44 mm: 4 px (0,31 mm) con 8 moduli di margine per lato, barre alte 5,6 mm.
- Code 128 a 14 cifre sul 40 mm: 3 px (0,23 mm) con 9 moduli per lato, barre alte 5,3 mm.

La prova deve confrontare le due versioni: a tavolino non si può decidere.

**Cosa non dicono questi conti.** Ho simulato lo schermo tondo e riletto i codici con ZXing: con i margini
pieni li legge tutti, **anche quelli a 1 px** [misurato]. Quindi la rilettura al computer non prova niente
sulle casse. Restano fuori riflessi, disposizione dei sotto-pixel, luminosità, distanza e modello dello scanner.

### Altri limiti pratici

- **Scanner laser.** Quelli non a immagine leggono male o per niente gli schermi (solo dai risultati di
  ricerca), ma è un limite che riguarda anche il telefono. Per questo nella prova il telefono fa da confronto.
- **Posizione del polso.** Con uno scanner a pistola è facile; su un lettore piano o in una cassa automatica
  bisogna girare il polso, e un gesto può chiudere la schermata.
- **Google Wallet** mostra già le tessere fedeltà su Wear OS, e
  [Google avvisa](https://support.google.com/wallet/answer/14260807?hl=en) che i codici fitti possono non
  leggersi secondo luminosità, contrasto e scanner. In quel caso consiglia di aprirli sul telefono: è la
  conferma ufficiale del limite, e il comportamento da copiare.

---

## 3. Come far arrivare le tessere

**Indipendente o collegata al telefono?** Tutte e due le cose, in momenti diversi: **i dati nascono sul
telefono, ma in cassa l'orologio è autonomo**. Senza telefono bisognerebbe scrivere i numeri a mano su 3 cm di
schermo, senza fotocamera. Leggendo dal telefono sul momento, invece, un Bluetooth staccato lascerebbe
senza tessera proprio in cassa.

| | A. Data Layer (Play Services) | B. App autonoma | C. Bluetooth diretto |
|---|---|---|---|
| Come | Il telefono pubblica le tessere, il sistema le copia sull'orologio | Tessere inserite sull'orologio | Il telefono fa da server, l'orologio chiede le tessere |
| Peso APK telefono | **+122.093 byte** (4,6%), o **+138.689** con la correzione qui sotto [misurato] | 0 | Quasi 0, solo API del framework (stima) |
| In cassa senza telefono né rete | Sì, con la copia locale | Sì | Sì, con la copia locale |
| Aggiornamento | Automatico, anche dopo un distacco | A mano, due elenchi da tenere allineati | Solo a telefono vicino e con il servizio attivo |
| Privacy | Può passare dai server Google, cifrato end-to-end | Tutto sull'orologio | Solo tra i due dispositivi |
| Permessi nuovi sul telefono | Nessuno [misurato] | Nessuno | `BLUETOOTH_CONNECT`, da chiedere |
| Varianti | Meglio solo `play` | Tutte e due | Tutte e due |
| Complessità | Media | Bassa, ma scomoda per chi la usa | Alta |

### A. Data Layer: consigliata

- [Funziona solo se pacchetto e firma sono uguali](https://developer.android.com/training/wearables/data/overview)
  su telefono e orologio. Nessun'altra app vede i dati.
- [`DataClient`](https://developer.android.com/training/wearables/data/client-types) conserva i dati e funziona anche
  offline. [Limite di 100 KB](https://developer.android.com/training/wearables/data/data-items) per elemento:
  bastano per centinaia di tessere senza immagini.
- **Privacy, il punto delicato.** Google scrive di considerare che i dati "possono a un certo punto usare
  server di Google", cifrati end-to-end, e per `DataClient` che i dati **sono salvati nel cloud** anche quando
  c'è il Bluetooth. Non è un nostro backend, ma le tessere escono dal telefono.
- **Intoppo trovato** [misurato]: la libreria porta una vecchia `androidx.fragment` e la build di release si
  ferma per un errore lint (`InvalidFragmentVersionForActivityResult`). Si risolve dichiarando una versione
  recente di `androidx.fragment` (+138.689 byte in tutto); spegnere quel controllo costa meno
  (+122.093 byte) ma nasconde un avviso.
- È una libreria proprietaria: complica una futura uscita su F-Droid. Se metterla nella variante `github` ponga
  problemi con la GPL-3.0 è una domanda legale che qui non so risolvere.

### B. App autonoma

Rispetta la privacy meglio di tutte, ma senza fotocamera si scrive tutto a mano. Scaricare le tessere da un
server richiederebbe un account o un backend, esclusi dai principi del progetto. Da scartare come
soluzione unica.

### C. Bluetooth diretto

È la strada di [Catima](https://catima.app/faq/), con un'app per Wear OS dall'agosto 2026, presente anche sul
Play. Ci sono però tre problemi:

- Google [sconsiglia i canali diversi dal Data Layer](https://developer.android.com/training/wearables/data/overview)
  tra telefono e orologio.
- [Qualsiasi dispositivo Bluetooth collegato può interrogare l'app](https://izzyondroid.org/docs/devpractices/ProprietaryLibraries/),
  quindi serve scrivere un'autenticazione propria.
- Servono un [permesso da chiedere all'utente](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)
  e un componente sempre pronto a rispondere.

Resta il piano B se non vuoi librerie Google.

### Altre strade scartate

- **File di sincronizzazione attuale**: si sceglie con il selettore di file di Android. Che sull'orologio
  ci sia un selettore con Drive è **[non confermato]**.
- **Notifica con l'immagine del codice**, inoltrata all'orologio: nessun controllo su pixel e luminosità.
- **Via cavo o `adb`**: solo per la prova.

### Cosa mandare

Per ogni tessera attiva e non personale: id, nome, **contenuto del codice già pronto**, numero in chiaro,
formato, colore, preferita, posizione. Il prefisso di OVS (`CodePrefix`) lo applica il telefono, così
l'orologio non ha bisogno del catalogo. Mai note, foto, etichette, scadenze, statistiche o luoghi.

---

## 4. Struttura del progetto

### Moduli

La regola "un solo modulo `:app`" va cambiata: Google
[non ammette un unico APK](https://developer.android.com/training/wearables/packaging) per telefono e orologio.

- **`:app`** resta com'è, più il codice che pubblica le tessere (solo variante `play`).
- **`:wear`** nuovo: lista, schermata del codice, ricezione dei dati.
- **`:core`** nuovo, Kotlin puro: il codice in comune. Va creato **solo se la prova riesce**.

**Riusabile così com'è** (nessun import Android): `BarcodeEncoder`, `CodeFormat`, `CodePrefix`, `PersonalData`,
`Card`, `CardJson`, `CardQuery`, `CardColors`, con i loro test JVM (`CardJson` usa `org.json`, già in Android e
da aggiungere solo per compilare un modulo puro). Con `CardQuery.lockScreen` c'è già la
regola "attive e non personali", nello stesso ordine della lista.

**Da rifare**: `BarcodeLayout` ragiona su un rettangolo e 12 moduli di margine per lato; per il tondo serve un
calcolo suo. `CardStore` usa `AtomicFile` di Android: si riusa l'idea, non il file in un modulo puro.
Tutta l'interfaccia Compose del telefono non serve.

### Librerie e peso dell'app per orologio [misurato]

APK di release con R8, firma di debug, contenuto minimo (una lista e un codice):

| Contenuto | Byte |
|---|---|
| View del framework + ZXing | 137.137 |
| Compose per Wear OS Material 3 1.7.2 + ZXing | 1.777.077 |
| Come sopra + ricezione Data Layer | 1.981.670 |
| Come sopra + riquadro (tile) e complicazione | 2.735.549 |

- **Consiglio**: Compose per Wear OS per l'app vera, perché dà già liste curve, ghiera e "scorri per
  chiudere". Per la prova bastano le View.
- La 1.7.2 chiede `compileSdk 37` e AGP 9.1.0 (letto nei file della libreria): **compatibile con il progetto di
  oggi**. La 1.8, ancora in beta, vuole
  [`compileSdk 37.2`](https://developer.android.com/jetpack/androidx/releases/wear-compose), che richiede
  [AGP 9.4 e un Android Studio più nuovo](https://developer.android.com/training/wearables/versions/7-1).
- Riquadro e complicazione costano 754 KB: un motivo in più per rimandarli.

### Identità e versioni

- **`applicationId`**: lo stesso, `io.github.loller111.cantacard`. È
  [un requisito del Play](https://developer.android.com/docs/quality-guidelines/wear-app-quality) (WO-G7) e del Data Layer.
- **Firma**: la stessa chiave. Sul Play la chiave di firma è già quella di GitHub, quindi l'orologio dovrebbe
  parlare anche con un telefono che ha l'APK di GitHub. Da ricontrollare in Play Console → Integrità dell'app.
- **`versionCode`**: [unico tra telefono e orologio](https://developer.android.com/training/wearables/packaging).
  Proposta: l'orologio parte da `360000001` e sale di 1; il telefono continua da 38. `versionName` in comune.
- **`standalone`**: `false`, perché per avere le tessere serve l'app del telefono.

### Pubblicazione

- Stessa scheda del Play, ma [canale dedicato a Wear OS](https://support.google.com/googleplay/android-developer/answer/13295490),
  con AAB, test chiuso, almeno uno screenshot quadrato e revisione propria.
- **Rischio per l'app del telefono**: se la parte Wear non passa la revisione, può
  [bloccare gli aggiornamenti della scheda](https://developer.android.com/docs/quality-guidelines/wear-app-quality)
  finché non la si toglie.
- **Fondo nero obbligatorio** (WO-V13), mentre un codice vuole il bianco. Proposta: app nera e bianco solo nella
  fascia del codice. Che la revisione lo accetti è **[non confermato]**.
- **[non confermato]**: se per il canale Wear OS vadano rifatti i 12 tester per 14 giorni.
  La [pagina di Google](https://support.google.com/googleplay/android-developer/answer/14151465) non ne parla.
- **GitHub: mai allegare l'APK dell'orologio alle release `v…` del telefono.** `UpdateJson.newestApk` prende il
  primo file `.apk` che trova, e potrebbe proporre a tutti l'app sbagliata. Inoltre sull'orologio si
  installerebbe solo con `adb`: conviene distribuirla solo dal Play.

### GitHub Actions

- `build.yml`: aggiungere test e build di `:wear` e la sua misura.
- `release.yml`: un AAB in più, con lo stesso controllo del certificato.
- `emulator.yml`: esistono immagini `android-wear` per API 30, 33 e 34 e `android-wear-signed` per API 36 (elenco
  di `sdkmanager`). Il test utile è lo stesso di `ShowCardTest`: catturare lo schermo e rileggere il codice.
  Che l'azione usata oggi avvii anche le immagini `-signed` è **[non confermato]**.
- Il passaggio telefono-orologio richiede due emulatori abbinati: meglio provarlo a mano sul tuo orologio.
- La sessione cloud ha compilato CantaCard senza Actions, installando l'SDK in una cartella temporanea
  [misurato]: può quindi preparare anche l'APK della prova.

---

## 5. Prima versione

**Dentro**

- Lista delle tessere attive, preferite in cima, stesso ordine del telefono.
- Tocco → codice al massimo della luminosità, schermo acceso per 2 minuti, nome sopra e numero sotto.
- **Codice troppo fitto**: niente barre illeggibili, ma il numero grande e "Usa il telefono per questo codice".
- Copia locale sull'orologio, esclusa dal backup di Android.
- Sul telefono, interruttore "Tessere sull'orologio", **spento all'inizio** come "Tessere senza sbloccare".
  Spegnerlo cancella le tessere dall'orologio.

**Tessere personali: mai sull'orologio.** Ci sono tre motivi:

- Il codice fiscale in Code 39 non è comunque leggibile lì.
- I dati possono passare dai server di Google.
- L'orologio al polso resta sbloccato, e su alcuni modelli
  [anche per un po' dopo averlo tolto](https://developer.android.com/training/wearables/versions/5/changes) se il
  rilevamento del polso è spento.

Il filtro va fatto **sul telefono, prima di inviare**. Se una tessera diventa personale, va tolta dall'orologio.
Anche Google Wallet esclude dall'orologio le tessere sanitarie.

**Riquadro e complicazione: dopo.** Il primo passo utile è un riquadro con 2-4 preferite che apre la tessera;
poi una complicazione che apre la lista. Il codice non va mai disegnato nel riquadro: lì l'app non controlla
la luminosità.

**Fuori**: aggiunta e modifica, scansione, tessere vicine, loghi (basta il colore), foto, ricerca, etichette,
archivio, backup, grafica delle feste, iPhone (il Data Layer
[non funziona con iOS](https://developer.android.com/training/wearables/data/data-items)).

---

## 6. Privacy e "Sicurezza dei dati"

**Informativa: va modificata** (`docs/privacy.html` e `docs/en/privacy.html`), prima dell'uscita. Oggi dice che
le tessere restano sul telefono e che nessuna connessione le contiene: col Data Layer acceso non sarebbe più vero.
Serve una sezione "Tessere sull'orologio" che dica:

- quali dati partono, solo se attivi la funzione, e che le tessere personali sono escluse;
- che il trasferimento lo gestisce Google Play Services, via Bluetooth o tramite i server di Google, cifrato
  end-to-end;
- che sull'orologio resta una copia, e come cancellarla: spegnendo l'interruttore o disinstallando
  l'app dall'orologio. Disinstallare solo quella del telefono potrebbe non bastare **[non confermato]**.

**Modulo del Play: probabilmente resta "nessun dato raccolto".** Google
[esclude dalla dichiarazione](https://support.google.com/googleplay/android-developer/answer/10787469) i dati
cifrati end-to-end che nessun intermediario può leggere, e descrive così il Data Layer. Che le due pagine si
applichino insieme a questo caso è una mia lettura: **[non confermato]** da una risposta esplicita. Va
aggiornata anche la motivazione in `play/README.md`, che oggi dice "tutto resta sul telefono".

Con il Bluetooth diretto i dati non passano da Google, ma l'informativa va aggiornata lo stesso
(nuovo permesso e copia sull'orologio).

---

## 7. La prova da fare per prima

### L'app

Un'app usa e getta: tre codici inventati, si passa dall'uno all'altro con un tocco. View del framework, ~140 KB, nessun
permesso, nessuna rete, `minSdk 30`. Pacchetto diverso (`io.github.loller111.cantacard.prova`) e firma di debug, così non
tocca CantaCard. Mai su Play o nelle release.

Una pressione lunga alterna **margini pieni** e **modulo più grande con margini stretti**. In piccolo mostra
pixel per modulo, dimensioni dello schermo e livello API, per confermare la sezione 1.

| # | Formato | Contenuto inventato | Cosa ci dice |
|---|---|---|---|
| 1 | EAN-13 | `9521234567899` | Il caso decisivo |
| 2 | Code 128, 14 cifre | `95212345678901` | Il limite realistico dei Code 128 |
| 3 | QR | `CANTACARD-PROVA-01` | Il caso facile: se fallisce, il problema è lo schermo |
| 4, facoltativo | Code 128, 20 cifre | `95212345678901234567` | Quanto si può spingere |

`952` è il [prefisso GS1 per dimostrazioni ed esempi](https://ref.gs1.org/standards/genspecs/): l'EAN-13 non corrisponde
a prodotti veri. Non usare numeri che iniziano per 2: GS1 li riserva
a usi locali, e una cassa potrebbe scambiarli per un articolo.

### Installarla dal PC Windows via Wi-Fi

Passi da [Google](https://developer.android.com/training/wearables/get-started/debug-wifi) e
[Samsung](https://developer.samsung.com/sdp/blog/en/2024/04/30/connect-galaxy-watch-to-android-studio-over-wi-fi).
I nomi dei menu in italiano possono cambiare un po'.

1. Collega orologio e PC alla **stessa rete Wi-Fi** (non quella ospiti).
2. Sull'orologio: Impostazioni → Info sull'orologio → Informazioni software → tocca **5 volte** "Versione software".
3. Impostazioni → Opzioni sviluppatore: accendi "Debug ADB", "Disattiva Wi-Fi automatico" e "Debug wireless".
4. In "Debug wireless" tocca "Abbina nuovo dispositivo": compaiono codice, indirizzo IP e porta.
5. Sul PC apri PowerShell. `adb` è già installato con Android Studio:

   ```powershell
   $adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
   & $adb pair IP:PORTA_ABBINAMENTO      # poi scrivi il codice mostrato dall'orologio
   & $adb connect IP:PORTA_CONNESSIONE   # porta diversa: è nella schermata "Debug wireless"
   & $adb devices                        # l'orologio deve comparire come "device"
   & $adb -s IP:PORTA_CONNESSIONE install -r prova-orologio.apk
   ```

6. Alla fine: `& $adb -s IP:PORTA_CONNESSIONE uninstall io.github.loller111.cantacard.prova`, poi spegni
   "Debug wireless" e "Debug ADB".

Se non si collega: `adb kill-server`, poi spegni e riaccendi "Debug wireless". Con reti che isolano i
dispositivi, Google consiglia l'hotspot del telefono.

### Come provare in cassa

1. Aggiungi gli stessi codici a CantaCard **sul telefono**, come "Altro negozio".
2. A casa: luminosità davvero al massimo? I codici si leggono con "Scansiona" di CantaCard? Se no, si corregge
   prima di uscire.
3. Vai in **almeno 5 negozi** con lettori diversi: pistola, lettore piano, cassa automatica. Chiedi il permesso,
   senza fila e **prima** che si apra uno scontrino.
4. Per ogni codice: **prima il telefono, poi l'orologio**, al massimo 3 tentativi. Vale come "letto" il bip o
   un messaggio tipo "codice sconosciuto".
5. Se la cassa non reagisce nemmeno al telefono, quel codice lì non conta: la cassa ignora quel formato.

| Negozio, tipo di lettore | Codice | Telefono | Orologio, margini pieni | Orologio, modulo grande | Tentativi |
|---|---|---|---|---|---|
| | | | | | |

### Quando fermarsi

Le soglie sono una mia proposta. Si contano solo le casse in cui il telefono ha funzionato.

| Risultato dell'orologio | Decisione |
|---|---|
| EAN-13 letto in **meno di metà** delle casse | **Fermare il progetto** |
| Solo il QR funziona | **Fermare**: le tessere col codice a barre resterebbero fuori |
| EAN-13 in almeno 4 casse su 5, entro 2 tentativi | Proseguire con la sezione 5 |
| Via di mezzo | Altre 5 casse; se non migliora, fermare |
| EAN-13 bene, Code 128 a 14 cifre no | Proseguire, con "Usa il telefono" per i Code 128 |

Un secondo motivo per fermarsi lo controlli subito: guarda i formati delle **tue** tessere. Se la maggior parte è
in Code 39 o in Code 128 lunghi, l'orologio serve a poco anche se la prova riesce.

**Ancora prima, senza scrivere niente (facoltativo)**: se Google Wallet accetta una tessera inventata, il codice
compare anche sull'orologio e dà una prima idea. Non sostituisce la prova: non sappiamo a che misura lo disegna.

---

## 8. Scelte che spettano a te

| # | Scelta | La mia proposta |
|---|---|---|
| 1 | Fare la prova in cassa? | **Sì**, e niente altro finché non c'è il risultato |
| 2 | Dove tenere il codice della prova? | Cartella separata su un branch dedicato, mai unito a `main` |
| 3 | Vanno bene le soglie per fermarsi? | Sì: sotto metà ci si ferma, da 4 su 5 si prosegue |
| 4 | Accetti che le tessere possano passare, cifrate end-to-end, dai server di Google? | **Sì**, se la funzione è spenta all'inizio e spiegata. Se no: Bluetooth diretto, più lavoro |
| 5 | Accetti Play Services nell'APK del telefono (+135 KB)? | Sì, ma **solo nella variante `play`** |
| 6 | Passare da uno a tre moduli (`:app`, `:wear`, `:core`)? | Sì, solo dopo la prova riuscita |
| 7 | Tessere personali sull'orologio? | **Mai**, nemmeno con lo sblocco |
| 8 | Codici troppo fitti? | Mostrare il numero grande e "Usa il telefono" |
| 9 | Riquadro e complicazione nella prima versione? | No, nella seconda |
| 10 | Distribuzione dell'app per orologio? | Solo Google Play; mai un APK nelle release GitHub del telefono |
| 11 | Compose o View per l'app vera? | Compose per Wear OS (circa 2 MB sull'orologio, niente sul telefono) |

---

## Come sono stati ottenuti i numeri

- **Pesi del telefono**: copia usa e getta di `main` (0.5.5), variante `play` di release, prima e dopo aver aggiunto
  `play-services-wearable` 20.0.1 con un invio minimo: 2.637.886 → 2.759.979 byte (controllo lint saltato) o
  2.776.575 byte (con `androidx.fragment` 1.8.9). Il codice vero aggiungerà qualche KB.
- **Pesi dell'orologio**: progetto di prova fuori dal repo, con `BarcodeEncoder` e `CodeFormat` di CantaCard.
- **Codici**: matrici di ZXing 3.5.4, pixel = diametro dichiarato da Samsung diviso i pixel. Millimetri nominali,
  non misurati su un orologio vero.
- **Non provato**: nessuna app è stata eseguita su un orologio o su un emulatore Wear OS.
