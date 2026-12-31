# ConClaude

Hub di cloud gaming per Android TV (Xiaomi TV Stick). Apre il lettore TV di ogni servizio, che usa il
decodificatore video della chiavetta senza passare da un browser: le app di GeForce NOW e Boosteroid,
e per Xbox il lettore del ramo `xbox-player` (XStreaming modificato, AGPL-3.0).
Se un lettore manca, l'hub aiuta a installarlo; scaricandole e installandole da sé dopo averne controllato la firma; il browser interno resta come riserva, più lenta (e per Amazon Luna, che non ha un'app per questa TV).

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
