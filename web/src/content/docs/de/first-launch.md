---
title: Erster Start
description: Dein erster Start von MangoClient und deine erste Runde.
---
## Die Begrüßung

1. **Willkommen.**
2. **Sprache**: English oder Deutsch (später in den Einstellungen änderbar).
3. **Konto**: Microsoft oder ein Offline-Name. Siehe [Anmelden](doc:sign-in/).
4. **Fertig**: Mit dem Linux-AppImage kannst du hier **In deinen Apps anzeigen** ankreuzen.

**Launcher öffnen** startet eine kurze Tour durch die Seitenleiste, am Ende steht **Erste Instanz erstellen**.

## Dein erstes Profil

Klick auf **Neue Instanz** (das Plus in der Seitenleiste) und leg fest:

- **Symbol**: hochladen, einen zufälligen Block aus deinen Spieldateien würfeln oder eine Farbe wählen.
- **Name**.
- **Loader**: Vanilla, Fabric, Quilt, Forge oder NeoForge.
- **Spielversion** und **Loader-Version**.

Fabric-Profile bekommen Fabric API, Fabric und Quilt außerdem MangoConfig, falls es das für die Version gibt. Mehr unter [Profile](doc:profiles/).

![Neue Instanz: Symbol, Name, Loader und Versionen auf einer Seite](shot:new-instance "Neue Instanz mit den echten Loader-Logos.")

## Das erste Spielen

Beim ersten Start einer Version lädt der Launcher alles Nötige und zeigt jeden Schritt: Vorbereiten, Java, Loader, Herunterladen, Account, Starten.

- **Java**: Fehlt es, lädt MangoClient Eclipse Temurin für die Version. Du kannst es auch vorher in den Profil-Einstellungen installieren.
- **Spielmenü (Chromium)**: Profile mit MangoConfig laden es einmal (etwa 120 MB, per SHA-512 geprüft). Klappt das nicht, startet das Spiel trotzdem und versucht es beim nächsten Mal.

Weiter: [Anmelden](doc:sign-in/).
