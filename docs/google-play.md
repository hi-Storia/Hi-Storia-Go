# Pubblicazione su Google Play

Hi-Storia Go si pubblica su Google Play con un account **personale** intestato a Stefano Colarelli.

Nel repository è già pronto tutto quello che si può preparare prima:

| Che cosa | Dove |
| --- | --- |
| App bundle firmato (`.aab`) | artifact `HiStoriaGo-<versione>-google-play` del workflow *Release* (vedi [release.md](release.md)) |
| Nome, descrizioni, novità | `fastlane/metadata/android/it-IT/` |
| Icona, copertina, schermate | `fastlane/metadata/android/it-IT/images/` |
| Informativa sulla privacy | [privacy.md](privacy.md), uguale a quella dentro l'app |
| Risposte ai moduli | qui sotto |

Il resto lo può fare solo Stefano Colarelli, perché servono la sua identità, un pagamento, le password e
il consenso ai contratti di Google.

## Quanto ci vuole

Google non fa pubblicare subito gli account personali nuovi: prima vuole un test con altre persone.

1. Account e verifica dell'identità: Google non dichiara un tempo.
2. Test chiuso: almeno **12 persone iscritte per 14 giorni di seguito**.
3. Richiesta di accesso alla produzione: di solito fino a 7 giorni.
4. Revisione della versione pubblica: fino a 7 giorni, di più in casi eccezionali.

Il primo passo e l'invito ai tester si possono fare insieme, oggi. Intanto l'app si può già distribuire da
GitHub.

## 1. Aprire l'account

1. Da [play.google.com/console/signup](https://play.google.com/console/signup), con l'account Google di
   Stefano Colarelli (meglio se ha la verifica in due passaggi), scegliere l'account **personale**.
2. Nome sviluppatore: `Stefano Colarelli`. Email pubblica: `info@hi-storia.it`, la stessa che il sito
   indica già per la privacy. Sito: `https://www.hi-storia.it`.
3. Pagare 25 dollari, una volta sola, con una carta intestata a lui.
4. Verificare documento, email e telefono. Nome e indirizzo arrivano dal profilo pagamenti di Google.
5. Dalla pagina iniziale della console, aprire l'attività che chiede di verificare un dispositivo: serve un
   telefono vero con Android 10 o successivo, senza root, e l'app Play Console.

Su Google Play si vedranno nome, paese ed email.

### Professionista o no

Alla creazione dell'account Google chiede se si è un **professionista** secondo le norme europee sui
consumatori, cioè se si pubblica per la propria attività commerciale o professionale. Risponde chi pubblica, e
una dichiarazione falsa può far rimuovere l'app: nel dubbio conviene sentire il commercialista prima di aprire
l'account.

Rispondendo sì, **indirizzo e telefono diventano pubblici** e Google chiede il link ai termini di servizio
dell'app. La risposta si cambia in *Gestisci account > Dettagli account > Informazioni personali*.

## 2. Creare l'app

*Crea app*, poi: nome `Hi-Storia Go`, lingua predefinita italiano, tipo app, gratuita. Un'app gratuita non può
diventare a pagamento.

### La chiave di firma

Senza altre indicazioni Google firma l'app con una chiave sua. In quel caso chi ha installato l'app da GitHub
non potrebbe aggiornarla da Google Play, e viceversa: dovrebbe disinstallarla, perdendo il progetto se non ne
ha salvato una copia.

Per avere la stessa firma ovunque si dà a Google una copia di `historia-release.jks`, **prima di invitare i
tester**:

1. *Protetto con Play > Protezione del Play Store > Gestisci la firma dell'app di Google Play > Cambia chiave*;
2. *Fornire una copia della chiave di firma dell'app*;
3. seguire le istruzioni della pagina: si scarica lo strumento PEPK, si lancia il comando che la pagina mostra
   indicando il file `.jks` e l'alias `historia-release`, si carica il file cifrato che ne esce.

Password e file `.jks` non vanno dati a nessun altro. Google consiglia anche una chiave diversa per i
caricamenti: si può aggiungere più avanti, senza conseguenze per chi ha già l'app.

## 3. Compilare la scheda

*Aumenta il numero di utenti > Presenza nello Store > Scheda dello Store principale*. Testi e immagini sono quelli
di `fastlane/metadata/android/it-IT/`. Categoria: **Istruzione**.

Testo alternativo delle immagini, per chi usa un lettore di schermo:

| Immagine | Testo alternativo |
| --- | --- |
| `icon.png` | Il castello di Hi-Storia tenuto fra due mani |
| `featureGraphic.png` | La scritta gialla Un racconto da toccare, su fondo petrolio con spicchi che partono dal centro |
| `phoneScreenshots/1.png` | Pagina per chi visita: Tocca il modello, scritto grande in giallo, con la narrazione e la lingua scelte |
| `phoneScreenshots/2.png` | Scelta della lingua: italiano, inglese, arabo e francese, ognuna scritta nella propria lingua |
| `phoneScreenshots/3.png` | Un racconto in corso: il giallo riempie la pagina mentre la voce va avanti, in basso il tasto Ferma |
| `phoneScreenshots/4.png` | Gestione: una frase descrive l'audioguida; sotto, le pagine per contenuti, musica, smartphone e scheda |
| `phoneScreenshots/5.png` | Contenuti: i cinque audio di una versione, con nome e durata, e le voci di servizio |
| `phoneScreenshots/6.png` | Scheda elettronica: la soglia del tocco e una colonna per attivatore; la terza è gialla perché toccata |

## 4. Rispondere ai moduli

*Monitora e migliora > Norme e programmi > Contenuti app*.

| Modulo | Risposta |
| --- | --- |
| Norme sulla privacy | `https://github.com/hi-Storia/Hi-Storia-Go/blob/main/docs/privacy.md` |
| Annunci | No |
| Accesso all'app | Aggiungere le istruzioni qui sotto: senza modello il revisore vede un'app vuota |
| Classificazione dei contenuti | App diversa da giochi e social; No a tutte le domande su violenza, sesso, linguaggio, droghe, azzardo, contatti fra utenti, posizione, acquisti |
| Pubblico di destinazione | **18 anni e oltre**: la installa e la prepara un adulto. Comprendere i minori di 13 anni porta le norme per le famiglie |
| Sicurezza dei dati | L'app non raccoglie e non condivide dati: non ha il permesso di usare Internet |
| ID pubblicità | Non usato |
| App per enti pubblici, notizie, salute, funzioni finanziarie | No, nessuna |

Le voci audio di ogni progetto restano sul telefono e non passano da Google Play: dei loro contenuti risponde
chi le carica.

### Istruzioni per il revisore

Da incollare in *Accesso all'app*, dopo aver messo il link a un progetto da provare (un file salvato con *Copia e
ripristino > Salva una copia*, scaricabile senza accesso) e, se c'è, a un breve video con il modello vero:

> Hi-Storia Go is the audio player of a tactile model with touch sensors, connected by USB. No account is needed.
> A new installation is empty. To try the app without the model:
>
> 1. Download this sample project to the device: LINK
> 2. Open the app, tap "Apri un progetto ricevuto" (Open a received project) and choose the file.
> 3. Tap "Apri ai visitatori" (Open to visitors), choose a language, then tap a number: the story plays.
>
> Without the model the page says "Collega il modello" (Connect the model): this is expected.
> Management area: five quick taps on the logo, top left.
> Video with the real model: LINK

## 5. Prova interna

*Testa e rilascia > Test > Test interni*: caricare l'`.aab` e invitare solo chi prepara l'app. È disponibile in
pochi minuti e serve a verificare **con la scheda vera** il pacchetto che arriva da Google Play.

Chi è iscritto al test interno non può ricevere quello chiuso, finché non ne esce: i 12 tester non vanno
messi qui.

## 6. Test chiuso

*Testa e rilascia > Test > Test chiusi*: stesso pacchetto, elenco degli indirizzi Google dei tester, paesi in cui
si trovano, invio in revisione.

- Conviene invitarne 15 o 20: se qualcuno si cancella prima dei 14 giorni non conta più.
- Vanno bene persone vicine al progetto, con telefoni diversi: docenti, genitori, chi lavora nei musei.
- Google chiederà che cosa hanno detto i tester e che cosa è cambiato: conviene annotarlo man mano.

Messaggio pronto per invitarli:

> Ciao! Stiamo per pubblicare su Google Play Hi-Storia Go, l'app che dà voce ai modelli tattili. Ci aiuti a
> provarla? Serve un telefono con Android 8 o successivo.
>
> 1. Rispondi con l'indirizzo Google che usi sul telefono.
> 2. Riceverai un link: aprilo dal telefono, diventa tester e installa l'app.
> 3. Resta iscritto almeno 14 giorni di seguito: Google conta solo chi non si cancella.
> 4. Scarica il progetto di prova (LINK), aprilo con "Apri un progetto ricevuto" e ascolta qualche racconto.
>
> Scrivici che cosa non funziona o non si capisce: info@hi-storia.it. Grazie!

## 7. Pubblicare

1. Passati i 14 giorni, dalla dashboard dell'app chiedere l'accesso alla produzione e rispondere alle domande su
   test, app e modifiche fatte.
2. Con l'accesso, creare la versione di produzione con l'ultimo pacchetto provato e inviarla in revisione.
3. A versione pubblicata, aggiungere il link a Google Play nel `README.md` e nella
   [pagina Software del sito](https://www.hi-storia.it/audioguida-tattile/software/), che mostra ancora le
   schermate vecchie.

Per gli aggiornamenti bastano un nuovo `versionCode`, il tag, e il nuovo `.aab` nella produzione. Dal 2027 Google
chiede di registrare anche le app distribuite fuori da Google Play: l'account aperto qui vale per tutte e due.

## Pagine di Google

Lette il 27 dicembre 2026. Le regole cambiano spesso: in caso di dubbio valgono queste.

- [Account: che cosa serve](https://support.google.com/googleplay/android-developer/answer/13628312?hl=it) e
  [come si apre](https://support.google.com/googleplay/android-developer/answer/6112435?hl=it)
- [Stato di professionista](https://support.google.com/googleplay/android-developer/answer/17594752?hl=it)
- [Verifica del dispositivo](https://support.google.com/googleplay/android-developer/answer/14316361?hl=it)
- [Test richiesti agli account personali](https://support.google.com/googleplay/android-developer/answer/14151465?hl=it)
  e [come si preparano](https://support.google.com/googleplay/android-developer/answer/9845334?hl=it)
- [Firma dell'app](https://support.google.com/googleplay/android-developer/answer/9842756?hl=it)
- [Immagini della scheda](https://support.google.com/googleplay/android-developer/answer/9866151?hl=it)
- [Contenuti app](https://support.google.com/googleplay/android-developer/answer/9859455?hl=it),
  [sicurezza dei dati](https://support.google.com/googleplay/android-developer/answer/10787469?hl=it) e
  [pubblico di destinazione](https://support.google.com/googleplay/android-developer/answer/9867159?hl=it)
- [Codice ottimizzato e memoria, dal 15 febbraio 2027](https://support.google.com/googleplay/android-developer/answer/18852573?hl=it)
- [Verifica degli sviluppatori Android](https://developer.android.com/developer-verification/guides/faq)
