---
title: Anmelden
description: Microsoft- und Offline-Accounts, was gespeichert wird, Anmeldefehler.
---
## Microsoft

1. Klick **Mit Microsoft anmelden** (in der Einrichtung oder unter deinem Account in der Seitenleiste).
2. Melde dich im Fenster **Microsoft sign-in** an. Es speichert keine Cookies und öffnet nur Seiten von Microsoft, Xbox und Live.
3. Es schließt sich von selbst. Machst du es selbst zu, wird abgebrochen.

Dein Microsoft-Account muss Minecraft: Java Edition besitzen und ein Xbox-Profil haben.

## Offline-Accounts

Gib einen Namen ein (3 bis 16 Buchstaben, Ziffern oder Unterstriche) und füg ihn hinzu. Damit spielst du Einzelspieler und Server im Offline-Modus, immer mit dem Standard-Skin.

## Wechseln

Wähl einen Account über den Account-Button unten in der Seitenleiste. Spielen nutzt den ausgewählten. MangoConfig kann auch im Spiel wechseln, über den Account-Chip im Titelbildschirm.

## Was gespeichert wird

Nur das Microsoft-Refresh-Token, verschlüsselt mit einem Schlüssel aus dem Keystore deines Systems. Access-Tokens landen nie auf der Platte. Details: [Datenschutz und Sicherheit](doc:privacy/).

> [!NOTE]
> Ohne Keystore oder wenn er gesperrt ist, zeigt MangoClient **Anmeldung gilt nur für diese Sitzung**: Der Login bleibt nur im RAM, bis du den Launcher schließt. Abhilfe: Unter Linux GNOME Keyring oder KWallet installieren und entsperren, am Mac den Anmeldeschlüsselbund entsperren (Windows hat immer die Anmeldeinformationsverwaltung). Steht **Gesperrt** am Account, entsperr den Keystore und erneuere die Sitzung.

## Anmeldefehler

| Meldung | Lösung |
| --- | --- |
| Noch kein Xbox-Profil | Auf xbox.com anlegen, neu anmelden. |
| Xbox-Dienste im Land des Accounts nicht verfügbar | Nicht lösbar; Microsoft bietet dort kein Xbox Live an. |
| Altersprüfung nötig | Bei Microsoft bestätigen. |
| Kinderkonto | Ein Erwachsener muss es einer Microsoft-Familiengruppe hinzufügen, damit es online spielen kann. |
| Besitzt Minecraft: Java Edition nicht | Spiel auf dem Account kaufen oder den Account nehmen, der es hat. |
| Besitzt das Spiel, aber kein Profil | Minecraft-Namen auf minecraft.net anlegen. |
| Microsoft nicht erreichbar | Verbindung prüfen, nochmal versuchen. |

Ist die Sitzung abgelaufen, meldest du dich neu an und das Spiel startet von selbst.
