# Aarons Auktions - Client-Mod (Fabric 1.21.11)

Reine Client-Mod: Sie laeuft nur bei dir und funktioniert auf jedem Server (auch WindSMP).
Gebote sind /pay-Zahlungen an dich. Die Mod liest die Server-Systemnachrichten im Chat.

## Benutzung
- `/aarons` oeffnet das Menue
- Item aus dem Inventar waehlen, Zeit (Min/Sek oder Schnellwahl), Startgebot, Stack payments, Anti-Snipe -> Start
- Die Mod kuendigt Start, neue Hoechstgebote, Verlaengerung und Ende im Chat an
- Das Item bleibt bei dir; die Mod warnt, wenn es aus dem Inventar verschwindet
- Test ohne echtes Geld: `/aarons testpay <name> <betrag>`

## Wichtig: Zahlungsnachrichten
Die Mod erkennt Zahlungen per Regex aus `config/aarons_auktions_client.json` (`paymentPatterns`).
Die Standardmuster sind geraten. Zahlt dir jemand per /pay, schau wie die Chatnachricht aussieht
und passe das Muster an (Gruppen `player` und `amount` sind Pflicht).
Es werden nur Systemnachrichten ausgewertet, damit niemand Zahlungen im Chat vortaeuschen kann.

## Bauen
JDK 21 und Gradle 9.2+ noetig:

    gradle wrapper --gradle-version 9.2.1
    ./gradlew build        (Windows: gradlew.bat build)

Fertige Mod: `build/libs/aarons-auktions-client-1.0.0.jar` -> in `mods` legen, zusammen mit Fabric API 0.141.1+1.21.11.
