# Bollettometro: specifica per lo sviluppo

## Regola principale
Le schermate in `schermate/` sono il riferimento approvato. Riprodurre layout, testi, colori,
dimensioni e navigazione così come sono. Ogni differenza va chiesta prima di applicarla.
I file `.dc.html` sono il sorgente del mock: si leggono come riferimento, non si eseguono da soli.
I dati al loro interno sono di esempio.

## Piattaforma
- Android, distribuita come APK. Nessun server, dati solo sul telefono.
- Proposta tecnica: Kotlin, Jetpack Compose, database locale Room.

## Stile
- Arancione `#d9480f`, testo `#2b1a12`, testo secondario `#6b5348`, sfondo `#fff6f0`
- Verde WhatsApp `#0f6b3c`, rosso per eliminare `#a11212`
- Font Nunito (500, 700, 900), incluso nell'APK perché funzioni offline
- Pulsanti a pillola, schede bianche con angoli di 22 px

## Navigazione
Barra in basso: Casa, Bollette, Alloggi, Rubrica, Calendario.
Nuova bolletta: Nuova -> (Foto) -> Dati -> Contatori -> Chi paga quanto.

## Surpraissss
Pulsante nella prima pagina. Apre la foto `risorse/mamma.png` (inclusa nell'APK) con sotto la scritta
"ti voglio tanto bene mamma", cornice rosa, cuoricini ed emoji che pulsano. La foto è privata: non va in un repository pubblico.

## Dati
- **Appartamento**: nome, contatore luce (sì/no), contatore acqua (sì/no), contatto destinatario (0 o 1), archiviato
- **Contatto**: nome, numero WhatsApp
- **Bolletta**: tipo (luce/acqua), dal, al, data inserimento, consumo totale, totale in euro, prezzo unitario
- **Quota**: bolletta, appartamento, lettura precedente, lettura attuale, consumo, importo

Un contatto si collega al massimo a un appartamento, e un appartamento ha al massimo un destinatario.
La quota salva i valori del momento: lo storico non cambia se si modificano appartamenti o contatti.
"Togli appartamento" archivia, non cancella.

## Calcoli
- consumo = lettura attuale - lettura precedente
- quota = consumo x prezzo unitario, arrotondata al centesimo (metà per eccesso)
- casa principale = totale bolletta - somma delle quote
- Usare decimali esatti (BigDecimal), mai float
- Luce in kWh, acqua in m³: stesse schermate, cambiano etichette e unità

## Controlli
- Lettura attuale minore della precedente: avvisare e non proseguire
- Quote superiori al totale: avvisare
- Primo inserimento di un appartamento: chiedere anche la lettura iniziale

## Funzioni
- **WhatsApp**: apre `https://wa.me/<numero>?text=<testo>`; l'invio lo preme l'utente. Solo la quota di quell'appartamento.
  Testo: `Ciao! Bolletta <tipo> dal <dal> al <al>. Consumo: <consumo> <unità> x <prezzo> = <importo>`
- **Senza contatto collegato**: il pulsante porta a scegliere il contatto
- **Calendario**: tondo arancione sul giorno di inserimento, cerchio blu tratteggiato sulla scadenza
- **Promemoria**: notifica locale, luce ogni 2 mesi, acqua ogni 3
- **Foto**: lettura del testo sul telefono (ML Kit); i campi restano sempre da confermare

## Ordine di sviluppo
1. Calcoli, con test
2. Database
3. Schermate con inserimento manuale
4. WhatsApp, calendario, notifiche
5. Backup ed esportazione dei dati
6. Foto (servono bollette di esempio anonimizzate)

## Rilasci
GitHub Releases + Obtainium. Stessa chiave di firma per ogni versione (conservarne una copia),
`versionCode` crescente, migrazioni del database senza perdita di dati.
