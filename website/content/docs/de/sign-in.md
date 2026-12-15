---
title: Anmelden
description: Microsoft- und Offline-Accounts, was gespeichert wird und was die Anmeldefehler bedeuten.
---
## Microsoft

Wähle **Mit Microsoft anmelden** in der Einrichtung oder unter deinem Account in der Seitenleiste. Ein eigenes Fenster mit dem Titel **Microsoft sign-in** öffnet sich. Es ist privat (keine Cookies bleiben gespeichert) und ruft nur Seiten von Microsoft, Xbox und Live auf. Melde dich dort an; das Fenster schließt sich von selbst. Schließt du es selbst, wird die Anmeldung abgebrochen.

Du brauchst einen Microsoft-Account, der Minecraft: Java Edition besitzt und ein Xbox-Profil hat.

## Offline-Accounts

Gib einen Namen ein und füge den Account hinzu. Namen bestehen aus 3 bis 16 Buchstaben, Ziffern oder Unterstrichen. Mit Offline-Accounts spielst du Einzelspieler und Server im Offline-Modus. Ihr Skin lässt sich nicht ändern: Sie zeigen den Standard-Skin, wie das Spiel auch.

## Wechseln

Deine Accounts liegen nebeneinander unter dem Account-Button unten in der Seitenleiste. Wähl einen aus, um damit zu spielen. Das Spiel nutzt den Account, der beim Klick auf Spielen ausgewählt ist. MangoConfig kann Accounts auch im Spiel wechseln, über den Account-Chip auf dem Titelbildschirm.

## Was gespeichert wird

Gespeichert wird nur das Microsoft-Refresh-Token, verschlüsselt mit einem Schlüssel aus dem Keystore deines Systems. Access-Tokens landen nie auf der Festplatte. Details: [Datenschutz und Sicherheit](doc:privacy/).

> [!NOTE]
> Hat dein System keinen Keystore oder ist er gesperrt, zeigt MangoClient **Anmeldung gilt nur für diese Sitzung**: Die Anmeldung bleibt im RAM und ist weg, wenn du den Launcher schließt. Unter Linux installierst und entsperrst du GNOME Keyring oder KWallet; auf dem Mac entsperrst du den Anmeldeschlüsselbund; unter Windows ist die Anmeldeinformationsverwaltung immer da. Steht beim Account **Gesperrt**, entsperr den Keystore und erneuere die Sitzung.

## Anmeldefehler

| Was du siehst | Was zu tun ist |
| --- | --- |
| Noch kein Xbox-Profil | Leg eins auf xbox.com an und melde dich erneut an. |
| Xbox-Dienste sind im Land des Accounts nicht verfügbar | Microsoft bietet Xbox Live dort nicht an; der Launcher kann daran nichts ändern. |
| Altersprüfung nötig | Schließ die Prüfung bei Microsoft ab. |
| Kinderkonto | Ein Erwachsener muss es einer Microsoft-Familiengruppe hinzufügen, bevor es online spielen kann. |
| Besitzt Minecraft: Java Edition nicht | Kauf das Spiel auf diesem Account oder melde dich mit dem Account an, der es besitzt. |
| Besitzt das Spiel, hat aber kein Profil | Leg dein Minecraft-Profil (Namen) auf minecraft.net an. |
| Microsoft nicht erreichbar | Prüf deine Verbindung und versuch es erneut. |

Ist eine Sitzung abgelaufen, bittet dich der Launcher, dich erneut anzumelden. Danach startet das Spiel von selbst.
