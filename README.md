# ConClaude

Hub di cloud gaming per Android TV (Xiaomi TV Stick): apre i player web ufficiali di GeForce NOW,
Xbox Cloud Gaming, Boosteroid e Amazon Luna a tutto schermo dentro l'app, con un menu comune. Telecomando e gamepad fanno le stesse cose:
frecce per muoversi, OK/A per scegliere, Indietro/B per tornare, Indietro/B tenuto premuto per il menu.
In gioco il menu si apre con Indietro del telecomando o con Start + Select.

Built by Red-74.

## Sicurezza

- Nessuna password passa dall'app: gli accessi avvengono sulle pagine ufficiali dei servizi.
- Il player integrato apre solo pagine https dei servizi e dei loro login ufficiali; il resto è bloccato.
- Le credenziali non vanno nell'autocompletamento di Android; niente backup dei dati dell'app.
- Microfono e fotocamera sempre negati; nessuna statistica, nessun server proprio.
- "Esci da tutti i servizi" cancella sessioni e dati delle pagine dalla chiavetta.
- `app/conclaude-test.p12` è una chiave pubblica di sola prova: firma solo le build di test.

## Installazione

Downloader sulla TV → `https://github.com/ariccobello-git/conclaude/releases/download/<tag>/conclaude.apk`
