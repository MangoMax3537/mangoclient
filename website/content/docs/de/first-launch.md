---
title: Erster Start
description: Was passiert, wenn du MangoClient zum ersten Mal öffnest und zum ersten Mal spielst.
---
## Die Begrüßung

Der erste Start führt dich durch vier kurze Schritte:

1. **Willkommen.**
2. **Sprache**: English oder Deutsch. Du kannst sie später in den Einstellungen ändern.
3. **Konto**: Melde dich mit Microsoft an oder gib einen Namen für einen Offline-Account ein. Siehe [Anmelden](doc:sign-in/).
4. **Fertig**: Unter Linux mit dem AppImage kannst du hier **In deinen Apps anzeigen** ankreuzen.

**Launcher öffnen** schließt die Einrichtung ab und startet eine kurze Tour. Sie zeigt auf Neue Instanz, Start, Bibliothek, Entdecken, Server, Cosmetics, deinen Account und Einstellungen und endet mit **Erste Instanz erstellen**.

## Dein erstes Profil

Wähle **Neue Instanz** (das Plus in der Seitenleiste). Auf einer Seite legst du fest:

- das **Symbol**: eins hochladen, einen zufälligen Block aus deinen eigenen Spieldateien würfeln oder es mit einer Farbe anpassen,
- den **Namen**,
- den **Loader**: Vanilla, Fabric, Quilt, Forge oder NeoForge,
- die **Spielversion** und die **Loader-Version**.

Neue Fabric-Profile bekommen Fabric API. Fabric- und Quilt-Profile bekommen außerdem MangoConfig, wenn es für diese Minecraft-Version existiert. Siehe [Profile](doc:profiles/).

![Neue Instanz: Symbol, Name, Loader, Spielversion und Loader-Version auf einer Seite](shot:new-instance "Neue Instanz, mit den echten Loader-Logos.")

## Das erste Spielen

Der erste Start einer Version lädt herunter, was Minecraft braucht. Der Fortschritt zeigt jeden Schritt: Vorbereiten, Java, Loader, Herunterladen, Account, Starten.

- **Java**: Fehlt das passende Java, lädt MangoClient Eclipse Temurin für diese Minecraft-Version herunter. Du kannst es auch vorher in den Einstellungen des Profils installieren.
- **Spielmenü**: Der erste Start eines Profils mit MangoConfig wartet auf das Chromium des Spielmenüs (etwa 120 MB, einmal geladen, per SHA-512 geprüft). Der Schritt heißt **Spielmenü (Chromium)**. Schlägt der Download fehl, startet das Spiel trotzdem und der nächste Start versucht es erneut.

Weiter: [Anmelden](doc:sign-in/).
