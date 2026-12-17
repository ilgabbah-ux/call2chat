# Call2Chat: pubblicazione su Google Play

Pacchetto: `com.gabbah.call2chat` · versione 1.9.10 (22) · Android 10 e successivi · target API 36

## File
- `Call2Chat-1.9.10.aab`: da caricare nella Play Console.
- `Call2Chat-1.9.10.apk`: per provarla sul tuo telefono prima di pubblicare.
- `store/icona-play-512.png`: icona dell'app per la scheda dello Store (512×512, senza angoli arrotondati: li aggiunge Google).
- `Call2Chat-upload-key.jks`: chiave di caricamento. Da conservare; la password è in Drive "Progetti Claude/Call2Chat/Call2Chat-chiave-password.properties". Con la firma delle app di Google Play, se si perde si può chiedere a Google di sostituirla.

## Passi nella Play Console
1. **Crea app**: nome "Call2Chat", lingua predefinita Italiano (aggiungi Inglese), App, Gratuita.
2. **Prodotto in-app**: Monetizza → Prodotti → Prodotti in-app → crea con ID esatto `call2chat_pro`, nome "Call2Chat Pro", prezzo **4,99 €** (lancio: **2,99 €** per le prime settimane), prezzi degli altri Paesi calcolati da Google, Attivo. Il pulsante nell'app mostra da solo il prezzo impostato qui. Si può creare solo dopo aver caricato un AAB in un canale di test.
3. **Test chiuso**: carica l'AAB, aggiungi almeno 12 tester (es. l'EDT) per 14 giorni consecutivi, poi chiedi l'accesso alla produzione.
4. **Informativa privacy**: https://github.com/ilgabbah-ux/call2chat/blob/main/PRIVACY.md · email di contatto: ilgabbah@gmail.com
5. **Sicurezza dei dati**: l'app non raccoglie né condivide dati (tutto resta sul telefono). Acquisti gestiti da Google Play.
6. **Dettagli dello Store**: email dello sviluppatore ilgabbah@gmail.com.
7. **Accesso alle app**: nessun login richiesto.
8. **Pubblicità**: nessuna.
9. **Categoria**: Comunicazione.

## Scheda dello Store

**Titolo:** Call2Chat: rispondi a chi ti chiama (senza "WhatsApp" nel titolo: Google lo può rifiutare)

**Descrizione breve (80):**
Chi ti chiama e non è in rubrica riceve il tuo messaggio su WhatsApp in un tocco.

**Descrizione completa:**
Ti chiama un numero sconosciuto e non puoi rispondere? Call2Chat ti mostra subito una scheda, già durante la chiamata: un tocco e si apre WhatsApp (o SMS, Telegram, WeChat) con il tuo messaggio già scritto, pronto da inviare, anche con foto, video e PDF.

Perfetta per negozi, artigiani, campeggi, B&B, agenti e professionisti: nessun cliente resta senza risposta.

• Solo numeri che non hai in rubrica: amici e parenti non ricevono niente
• Messaggio personalizzato con link, listino, orari ed emoji
• Funziona con WhatsApp, WhatsApp Business, SMS, Telegram e WeChat
• Allega fino a 3 foto, 1 video e il tuo catalogo PDF
• Più messaggi pronti, con variabili come ora e data
• Doppia SIM: scegli su quale numero attivarla e con quale app rispondere
• Statistiche, tema scuro o chiaro, 7 lingue
• Orari di attività: solo in negozio, o solo fuori orario
• Pausa per lo stesso numero: non scrivi due volte alla stessa persona
• Numeri esclusi
• Storico delle ultime chiamate, per inviare anche più tardi
• Non blocca le chiamate, non legge la rubrica, non registra niente
• Tutto resta sul tuo telefono: niente account, niente pubblicità

100 messaggi gratis. Poi sblocchi Pro una volta sola, per sempre: niente abbonamento.

Call2Chat funziona con WhatsApp ma non è affiliata a WhatsApp o Meta.

**Altre lingue (dalla 1.9.5):** inglese (en-US), spagnolo (es-ES), portoghese (pt-PT), francese (fr-FR), tedesco (de-DE).
Testi completi in `store/listing.py`, screenshot `store/{lingua}_1..6.png`, copertine `store/copertina_{lingua}.png`.
Rigenerare: `./gradlew testGithubDebugUnitTest --tests '*StoreShotsTest*'` (con la cartella /home/claude/shots) poi `python3 compose.py` e `python3 cover.py` in /home/claude/shots.

## Novità 1.9.10
- Impostazioni: pulsante "Scrivi allo sviluppatore" (email con versione, modello del telefono e passaggi di configurazione mancanti già scritti; niente numeri né messaggi).
- Dopo ogni aggiornamento, una finestra con le novità della versione (una volta sola; non alla prima installazione).

## Novità 1.9.9
- "Chiamata persa" funziona anche sui telefoni con una SIM sola (nuovo passaggio "Chiamate perse" nella configurazione).
- Cancellando un messaggio pronto, riunione, guida, chi richiama, ferie, estero e lingue restano collegati al messaggio giusto.
- "Alla guida" si spegne da solo se il telefono si è riavviato o il vivavoce Bluetooth non è più collegato.
- Allegati in più passaggi (foto, poi video, poi PDF): il passaggio successivo non si perde se Android chiude l'app; resta anche una notifica di riserva.
- Invio dallo storico con l'app scelta per la SIM della chiamata.
- Storico: tocca il numero per "Salva in rubrica" o "Non scrivere più a questo numero".
- Esclusioni: un numero senza * esclude solo quel numero (prima bastava che finisse con le stesse cifre).
- Backup in ZIP (anche video grandi senza crash); si importano ancora i vecchi backup JSON. La prova Pro non si riattiva importando un vecchio backup.
- Samsung: scorciatoia alla pagina Batteria per "App in sospensione".
- Meno dati salvati (numeri già visti in un'unica voce ripulita dopo 30 giorni) e app più leggera.

## Novità 1.9.8
- Riunioni dal calendario: se c'è un impegno "occupato" in corso parte il messaggio "In riunione"; variabile {fine}/{end} con l'ora di fine (permesso Calendario).
- Alla guida: Android Auto o autoradio Bluetooth collegata → messaggio "Alla guida" (permesso Dispositivi nelle vicinanze).
- Chi richiama: secondo squillo dello stesso numero entro le ore di pausa → messaggio diverso.
- Numeri esteri per lingua: tedesco, francese, spagnolo con messaggi dedicati; gli altri usano il messaggio estero.
- Call center: esclusioni con prefisso (800*, +44*) e numeri segnalati come falsi da Android ignorati.
- Variabile {attività}/{business} con il nome dell'attività.
- Prova gratuita di Pro per 7 giorni (una volta sola), dal paywall.
- Priorità: Ferie > Guida > Riunione > Richiamata > Estero > Fuori orario > Predefinito.

## Novità 1.9.7
- Ferie: dal… al… con messaggio dedicato, si spegne da sola (alla prima accensione crea il messaggio "Ferie").
- Numeri esteri: prefisso diverso dal Paese del telefono → messaggio in un'altra lingua (crea "Estero (inglese)").
- Pulsante nelle impostazioni rapide (tendina) e widget Home: stato + inviati oggi, tocco = attiva/pausa.
- Variabili {posizione}/{maps}, {recensioni}/{reviews}, {sito}/{site} con i link impostati in Regole.
- Storico: segna "richiamato", promemoria "da richiamare" 2 ore dopo, esporta CSV; storico fino a 200 chiamate.
- Statistiche: orari di punta (ora del giorno e giorno della settimana).

## Novità 1.9.6
- Smartwatch: la notifica mostra un pulsante "Invia: …" per ogni messaggio pronto e "Tra 10 min" (promemoria che ripropone la notifica, se nel frattempo non hai già inviato).
- Chiamate perse su un canale di notifica a parte con vibrazione diversa (due colpi lunghi).

## Novità 1.9.5
- Notifica "Chiamata persa" (PhoneStateReceiver): se la chiamata riconosciuta squilla e non rispondi, la notifica si ripresenta.
- Modelli pronti per categoria (campeggio, B&B, idraulico, negozio, immobiliare) nella riga dei messaggi.
- Avviso quando restano 10 messaggi gratis; richiesta di recensione in-app dopo 10 invii (solo versione Play).
- Backup automatico Android di impostazioni e allegati (il contatore sopravvive alla reinstallazione) + esporta/importa JSON.
- R8 attivo: APK da 14,7 MB a 4,6 MB. Arresti anomali: Android vitals nella Play Console.

## Note tecniche
- Usa il ruolo "Filtro chiamate" di Android (CallScreeningService): Android passa all'app solo i numeri non in rubrica. Nessun permesso su rubrica, registro chiamate o accessibilità.
- Il contatore dei 100 messaggi conta ogni volta che si apre WhatsApp dalla notifica.
- Aggiornamento automatico all'apertura con gli aggiornamenti in-app di Google Play (funziona quando l'app è scaricata da Play).
- Compilare: `./gradlew bundleRelease` (serve `keystore.properties` con i dati della chiave, non nel repo).

## Due versioni dell'app
- **github**: APK in `download/`, si aggiorna da solo leggendo `download/version.json`.
  Per pubblicare un aggiornamento: alza versionCode/versionName, `./gradlew assembleGithubRelease`,
  copia l'APK in `download/Call2Chat.apk` e aggiorna `download/version.json` con lo stesso versionCode.
- **play**: `./gradlew bundlePlayRelease` → `app/build/outputs/bundle/playRelease/app-play-release.aab` da caricare in Play Console.
  Non contiene l'auto-aggiornamento (Google non lo permette): usa gli aggiornamenti in-app di Google Play.
