---
title: Logs und Abstürze
description: Logs lesen, Absturzgrund finden, ein Log teilen.
---
Der Tab **Logs** eines Profils hat drei Arten:

- **Spiel**: aus dem `logs`-Ordner des Profils.
- **Absturz**: aus `crash-reports`.
- **Launcher**: Downloads, Java und Start für dieses Profil. Eine Datei pro Profil unter `logs/` im Datenordner, bei jedem Start neu.

![Der Tab Logs mit Analysieren, Diagnose exportieren und Zu mclo.gs hochladen](shot:instance-logs)

## Log teilen

**Zu mclo.gs hochladen** lädt das Log hoch (max. 25.000 Zeilen) und gibt dir einen Link für Discord oder ein Issue. Hochgeladen wird erst, wenn du klickst.

## Warum ist es abgestürzt?

Rechtsklick aufs Profil, **Was ist passiert?**, oder **Analysieren** im Tab Logs. Der Launcher nennt wahrscheinliche Ursachen und wie sicher er ist: falsches Java, zu wenig RAM, Mod für eine andere Version, fehlende Abhängigkeit, falscher Loader, doppelte Mod, Mixin-Fehler, Grafiktreiber- oder Shader-Probleme, kaputte Welt, volle Platte, abgelaufene Sitzung.

## Diagnose exportieren

**Diagnose exportieren** speichert ein Zip mit Logs und Einstellungen für Bug-Reports, ohne deinen Home-Pfad, Benutzernamen, Tokens oder Logins.
