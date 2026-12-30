# ConClaude Xbox (test)

Lettore Xbox Cloud Gaming senza browser per Android TV, usato da ConClaude.
È una versione modificata di [XStreaming 2.14.0](https://github.com/Geocld/XStreaming) di Geocld, licenza AGPL-3.0 (vedi `LICENSE`).
Non è un'app di Microsoft. Uso personale.

Modifiche (30 dicembre 2026):

- tolto il componente di statistiche Umeng;
- tolti i permessi microfono, stato del telefono, archivio, installazione app e Bluetooth;
- nessun server di appoggio di terzi e nessun controllo aggiornamenti dell'app originale; elenco giochi incluso nell'app;
- nuova interfaccia per TV in `src/tv` (home a file di copertine, catalogo, ricerca, scheda gioco, accesso dal telefono, impostazioni, attesa) e testi italiani;
- caratteri Bricolage Grotesque e Figtree (licenza OFL, vedi `licenses`);
- comandi inviati subito, coda audio corta, audio e video separati, decodifica a basso ritardo;
- Wi-Fi a bassa latenza e richiesta della modalità gioco alla TV; statistiche che non rallentano più i comandi;
- solo 32 bit (Xiaomi TV Stick 4K), dati di velocità mostrati in gioco, italiano come lingua dei giochi.

Compilazione: `yarn install`, poi `cd android && ./gradlew assembleProdRelease` (JDK 17, NDK 23.1.7779620, Rust con `armv7-linux-androideabi`).
