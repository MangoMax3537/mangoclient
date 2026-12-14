---
title: Logs und Abstürze
description: Logs lesen, herausfinden, warum das Spiel abgestürzt ist, ein Log teilen.
---
Der Tab **Logs** eines Profils listet drei Arten:

- **Spiel**: die Logs von Minecraft aus dem `logs`-Ordner des Profils,
- **Absturz**: Absturzberichte aus `crash-reports`,
- **Launcher**: was der Launcher für dieses Profil getan hat (Download, Java, Start). Es liegt im Datenordner unter `logs/`, eine Datei pro Profil, und wird bei jedem Start ersetzt.

![Der Tab Logs: latest.log mit Analysieren, Diagnose exportieren und Zu mclo.gs hochladen](shot:instance-logs)

## Log teilen

**Zu mclo.gs hochladen** lädt das Log hoch (höchstens 25.000 Zeilen) und gibt dir einen Link, den du auf Discord oder in einem Issue einfügen kannst. Hochgeladen wird erst, wenn du es auswählst.

## Warum ist es abgestürzt?

Nach einem Absturz: Rechtsklick auf das Profil und **Was ist passiert?** wählen, oder **Analysieren** im Tab Logs. Der Launcher liest das Log und nennt wahrscheinliche Ursachen samt Sicherheit, zum Beispiel: falsche Java-Version, zu wenig Arbeitsspeicher, eine Mod für eine andere Minecraft-Version, eine fehlende Abhängigkeit, ein unpassender Loader, zwei Kopien derselben Mod, ein Mixin-Fehler, Probleme mit Grafiktreiber oder Shadern, eine beschädigte Welt, eine volle Festplatte oder eine abgelaufene Sitzung.

## Diagnose exportieren

**Diagnose exportieren** speichert ein Zip mit Logs und Einstellungen für einen Fehlerbericht. Der Pfad deines Home-Ordners, dein Benutzername, Tokens und Anmeldedaten werden daraus entfernt.
