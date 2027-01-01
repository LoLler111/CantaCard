# Pubblicazione su Google Play

Tutto quello che serve per la Play Console: testi della scheda (`listing-it.md`, `listing-en.md`),
grafica (`graphics/`) e qui sotto i passaggi e le risposte ai questionari.

Decisioni (dell'utente, 08/12/2026): account sviluppatore **personale** `LoLler111`, non commerciante,
email pubblica `cantacard.app@gmail.com`; **Play App Signing con la chiave attuale** (la stessa
dell'APK di GitHub, che fa anche da chiave di caricamento): app del Play e APK di GitHub hanno la
stessa firma e si passa dall'una all'altro senza perdere le tessere.

## La build per il Play

- Variante **`play`** (`app/build.gradle.kts`): uguale alla `github` ma senza il controllo
  aggiornamenti su GitHub Releases (`BuildConfig.UPDATE_CHECK = false`), vietato dalle norme del Play.
- L'AAB lo fa il workflow **Release** (`.github/workflows/release.yml`): firmato con la chiave vera,
  certificato controllato, poi lasciato come artifact `CantaCard-<versione>-play` nella pagina del
  run (Actions → Release → run → Artifacts). Con "Crea anche la release su GitHub" spento fa solo
  l'AAB, senza tag né release.
- In locale: `./gradlew bundlePlayRelease` → `app/build/outputs/bundle/playRelease/app-play-release.aab`.
- Ogni AAB caricato deve avere un `versionCode` mai usato prima sul Play.

## Primo caricamento

1. Play Console → **Crea app**: nome "CantaCard", lingua predefinita Italiano, App, Senza costi;
   accettare le dichiarazioni.
2. **Configura l'app** (le voci della dashboard): vedi "Risposte ai questionari" qui sotto.
3. **Test → Test interno → Crea nuova release**. Alla prima release la Console chiede la chiave di
   firma dell'app: scegliere **"Usa una chiave diversa" / "Esporta e carica una chiave da un archivio
   Java"** (non "Lascia che Google crei una chiave").
   - Scaricare dalla Console `pepk.jar` e la chiave pubblica di crittografia (`encryption_public_key.pem`).
   - Sul PC, nella cartella `%USERPROFILE%\cantacard-keys\` (dove c'è `cantacard-release.jks`), in
     PowerShell:
     ```
     & "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" -jar pepk.jar `
       --keystore=cantacard-release.jks --alias=cantacard --output=cantacard-play.zip `
       --include-cert --rsa-aes-encryption --encryption-key-path=encryption_public_key.pem
     ```
     Chiede la password del keystore e della chiave (sono la stessa, keystore PKCS12).
   - Caricare `cantacard-play.zip` nella Console, poi **cancellarlo** (contiene la chiave cifrata per
     Google: non va mai nel repo né altrove).
   - Dopo, in Integrità dell'app → Firma dell'app, il certificato della chiave di firma deve avere
     SHA-256 `46:21:95:2d:9c:35:0b:f3:6e:c9:4d:22:35:94:45:3b:87:45:74:96:e7:73:67:8c:b8:ea:10:e9:0e:80:a6:e5`.
4. Caricare l'AAB scaricato dagli artifact del workflow, note sulla versione da `listing-it.md`.
5. **Test chiuso** (obbligatorio per gli account personali): almeno **12 tester iscritti senza
   interruzioni per 14 giorni**. Test → Test chiuso → crea un canale, aggiungi una lista di email
   (account Google dei tester), promuovi la release dal test interno, poi manda ai tester il link di
   partecipazione. Meglio 15–20 persone, per non scendere sotto 12 se qualcuno esce.
6. Dopo i 14 giorni: Dashboard → **Richiedi l'accesso alla produzione** (questionario su come è andato
   il test), poi revisione di Google.

## Risposte ai questionari (Configura l'app)

- **Norme sulla privacy**: https://loller111.github.io/CantaCard/privacy.html (inglese:
  `/en/privacy.html`). Le pagine si pubblicano da `docs/` solo dopo il merge su `main`.
- **Accesso all'app**: tutte le funzionalità sono disponibili senza accesso o credenziali.
- **Annunci**: l'app non contiene annunci.
- **Classificazione dei contenuti** (IARC): categoria "Utilità, produttività, comunicazione o altro";
  no a violenza, sesso, linguaggio, droghe, gioco d'azzardo; nessuna interazione tra utenti, nessuna
  condivisione della posizione con altri utenti, nessun acquisto digitale. Risultato atteso: PEGI 3.
- **Pubblico di destinazione**: 13–15, 16–17, 18+ (non sotto i 13: niente norme per le famiglie).
  L'app non è pensata per attirare bambini.
- **App di notizie**: no. **App governativa**: no. **Funzionalità finanziarie**: nessuna.
  **App per la salute**: nessuna.
- **Sicurezza dei dati**: "La tua app raccoglie o condivide uno dei tipi di dati utente richiesti?"
  → **No**. Motivo: tutto resta sul telefono; la posizione si usa solo sul dispositivo; backup e
  sincronizzazione vanno solo dove l'utente sceglie con il selettore di Android; le richieste di rete
  (icone dai siti dei negozi, catalogo e posizioni dei negozi da GitHub) non contengono dati
  dell'utente. Account: l'app non permette di creare account.
  **Da ricontrollare prima della prima versione con le recensioni dentro l'app**: la
  [guida di Google](https://developer.android.com/guide/playcore/in-app-review) dice che quella libreria
  tratta dati inseriti dall'utente (stelle e testo della recensione, cifrati, pubblici sul Play Store) e che
  del modulo risponde lo sviluppatore. Decidere nella Console se dichiararli.
- **Provare il riquadro delle recensioni**: dal canale dei **test interni**, con l'account principale del
  Play Store e senza una recensione già lasciata (lì non c'è il limite di frequenza). Con un APK
  installato a mano di solito non compare.
- **Categoria**: Shopping. **Tag**: a scelta tra quelli proposti (es. tessere fedeltà, portafoglio).
- **Dettagli di contatto**: email `cantacard.app@gmail.com`, sito https://loller111.github.io/CantaCard/.

## Grafica

- `graphics/icon-512.png`: icona 512×512 (PNG a 32 bit; Google applica la maschera arrotondata).
- `graphics/feature-it.png`, `graphics/feature-en.png`: grafica in evidenza 1024×500 senza trasparenza.
- Rigenerarle con `node play/graphics/render.js play/graphics`, poi ImageMagick:
  `convert icon-512.raw.png -define png:color-type=6 icon-512.png` e
  `convert feature-it.raw.png -alpha off -define png:color-type=2 feature-it.png` (idem `en`).
- **Screenshot**: `screenshots/it-*.png` e `screenshots/en-*.png`, 1080×1920 (9:16), nell'ordine in cui
  caricarli: lista, tessera col codice a barre, tessera col QR, "Più tessere da una foto", modulo, "Qui
  vicino", impostazioni. Rifatti con la 0.5.5 il 25/12/2026. Si rigenerano con
  `tools/screenshots/take.sh` (istruzioni in cima al file), **solo su un emulatore** e con `-read-only`;
  servono Python e Pillow. Solo **negozi inventati** (`cards.py`) e niente rete, mai loghi o nomi di
  catene vere; data del 20 novembre, così non c'è la grafica delle feste.

## Aggiornamenti successivi

1. Alzare `versionCode`/`versionName`, scrivere le note (`.github/release-notes/` e `play/release-notes/`).
2. Actions → **Release** → Run workflow dal branch `main`, con **"Carica la bozza su Google Play"** acceso.
3. Finito il workflow: Play Console → CantaCard → **Produzione**. C'è la bozza con l'AAB e le novità in
   italiano e inglese: aprirla, controllarla e inviarla in revisione. **Il workflow non pubblica mai da solo.**

Senza la configurazione qui sotto, o con quella casella spenta, si fa come prima: scaricare l'AAB dagli
artifact del workflow e caricarlo a mano nella release di Produzione, con le novità di
`play/release-notes/<versione>.txt`. Testi della scheda e screenshot si caricano sempre a mano.

## Bozza automatica: configurazione (una volta sola)

La fa l'utente con il proprio account Google; servono circa 15 minuti. La chiave **non va mai** nel repo, in
chat o per email.

**1. Progetto e API su Google Cloud**
- Aprire https://console.cloud.google.com/ con lo stesso account della Play Console e creare un progetto
  (selettore in alto → Nuovo progetto), per esempio "CantaCard Play". Non va collegato alla Play Console.
- Aprire https://console.cloud.google.com/apis/library/androidpublisher.googleapis.com, controllare in alto
  che sia scelto quel progetto e premere **Abilita**.

**2. Account di servizio e chiave**
- Menu → IAM e amministrazione → **Account di servizio** → Crea account di servizio. Nome: `cantacard-release`.
  Saltare i passaggi facoltativi: nessun ruolo su Google Cloud.
- Copiare la sua email (`cantacard-release@….iam.gserviceaccount.com`).
- Aprire l'account → scheda **Chiavi** → Aggiungi chiave → Crea nuova chiave → **JSON**. Si scarica un file.

**3. Invito nella Play Console**
- https://play.google.com/console → **Utenti e autorizzazioni** → Invita nuovi utenti → incollare quella email.
- In **Autorizzazioni app** aggiungere solo CantaCard e accendere solo:
  - visualizzazione delle informazioni sull'app (sola lettura);
  - **release in produzione** ("Rilascia app in produzione, escludi dispositivi e utilizza la firma
    dell'app di Google Play", o un nome simile).
- Nessuna autorizzazione dell'account, né dati finanziari. Poi **Invita utente**.

Google non ha un permesso solo per le bozze di produzione: quello per i canali di test non copre le release di
produzione. È lo script a caricare sempre e soltanto bozze (`tools/play/upload_draft.py`). Con la chiave JSON
da sola nessuno può caricare un'app modificata (serve anche la chiave di firma), ma potrebbe agire sulle release
esistenti: va custodita come una password.

**4. Segreto su GitHub**
- Repo → Settings → Secrets and variables → Actions → **New repository secret**.
- Nome `PLAY_SERVICE_ACCOUNT_JSON`; valore: tutto il contenuto del file JSON, aperto con il Blocco note.
- Salvato il segreto, **cancellare il file JSON** dal PC, anche dal cestino.

**5. Prova**
- Actions → **Prova accesso a Google Play** → Run workflow. Non cambia niente: se va bene, il riepilogo elenca le
  release di produzione. Se risponde 401, 403 o 404 appena fatto l'invito, riprovare dopo qualche ora.

**Se serve bloccare tutto**: eliminare la chiave dall'account di servizio (Google Cloud) o togliere l'utente dalla
Play Console.

## Cosa controlla lo script

- Le release già pubblicate devono restare identiche, altrimenti annulla prima di confermare.
- Con una **revisione in corso** si ferma (Google di norma la annullerebbe): aspettare la fine e poi "Re-run
  failed jobs", che ripete solo il caricamento sul Play.
- Sostituisce una bozza di una versione precedente, ma non una vuota o più recente fatta a mano.
- Mentre gira (un paio di minuti) non modificare l'app nella Play Console: Google annullerebbe il caricamento.
- Test, senza rete: `python3 tools/play/test_upload_draft.py`.
