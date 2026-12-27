# Bollettometro

App Android per dividere le bollette di luce e acqua tra gli appartamenti. I dati restano sul telefono.

## Installarla sul telefono
1. Installare [Obtainium](https://github.com/ImranR98/Obtainium/releases).
2. In Obtainium: **Aggiungi app**, incollare `https://github.com/federicobiamonte/Bollettometro`, **Aggiungi**.
3. Installare e, quando Android lo chiede, permettere a Obtainium di installare app.

Senza Obtainium: scaricare il file `.apk` dall'ultima [release](https://github.com/federicobiamonte/Bollettometro/releases/latest).

## Rilasci
Ogni modifica che arriva su `main` passa i test e diventa una release `1.0.N`, firmata sempre con la stessa chiave
(secret `KEYSTORE_BASE64` e `KEYSTORE_PASSWORD`). **Conservare una copia della chiave**: senza, gli aggiornamenti
non si installano sopra l'app esistente.

## Sviluppo
Serve JDK 21 e l'SDK Android (piattaforma 37.2).

    ./gradlew testDebugUnitTest assembleDebug

Lo schema del database è in `app/schemas`: per cambiarlo alzare la versione e scrivere una migrazione.

## Differenze rispetto al mock in `design/`
- "Come la inseriamo?" chiede se la bolletta è di luce o di acqua.
- "Surpraissss" fa ogni volta una domanda; la foto è nell'app solo cifrata.
- Il prezzo al kWh o al m³ lo calcola l'app (totale diviso consumo; per i conguagli dell'acqua rimettendo gli acconti).
- Aggiunti i campi e gli avvisi richiesti dalla specifica (lettura iniziale, controlli, stati vuoti).
