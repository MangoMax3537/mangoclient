---
title: Mods und andere Inhalte
description: Von Modrinth installieren, updaten, Mods an- und ausschalten, eigene Jars nutzen.
---
**Entdecken** durchsucht Modrinth nach Mods, Modpacks, Ressourcenpaketen, Shadern und Datenpaketen. Filter nach Loader und Version, sortier nach Relevanz, Downloads oder Datum. Bei jedem Ergebnis steht, ob es auf Client, Server oder beiden läuft.

![Entdecken mit Installieren-Buttons](shot:discover)

Öffne ein Ergebnis für **Beschreibung** und **Versionen**. Ein Klick auf den Autor zeigt alle seine Projekte.

![Fabric API in Entdecken](shot:discover-project)

## Installieren

1. Klick **Installieren** und wähl ein Profil. Profile, die nicht passen, sind abgeblendet, mit Grund (falscher Loader oder Version, keine passende Datei, Typ nicht unterstützt).
2. Check den Plan mit den nötigen Mods: Pflicht-Abhängigkeiten sind fest angehakt, optionale nur, wenn du sie ankreuzt, vorhandene zeigen ihre Version. Konflikte kommen als Warnung.
3. Bestätige. Vorher wird nichts geladen.

## Die Inhalte eines Profils

Tabs: **Mods**, **Shader**, **Ressourcenpakete**, **Datenpakete**. Die Mod-Tabelle zeigt Projekt, Version, Seite und Aktionen. Markier mehrere, um sie auf einmal zu updaten, an- oder auszuschalten oder zu löschen.

![Der Mods-Tab von ZirtoCraft: 42 Mods, ein Update](shot:instance-mods)

- **Aktivieren/Deaktivieren** hängt `.disabled` an die Datei an oder entfernt es. Mods, von denen andere abhängen, werden nach einem Hinweis mitgeschaltet.
- **Alle aktualisieren** listet erst alle Updates; Haken raus zum Überspringen. Nicht mehr gebrauchte Abhängigkeiten bleiben.
- Bei jedem Start wird still nach Updates gesucht.

## Deine eigenen Jars

Jars, die du selbst in den `mods`-Ordner kopierst, tauchen nach **Neu laden** mit dem Tag **Lokale Datei** auf. Du kannst sie schalten und löschen, aber sie werden nie geupdatet. **Ordner öffnen** bringt dich hin.

## Shader

Shaderpacks kommen in den Tab **Shader** und brauchen eine Shader-Mod wie Iris im selben Profil (gibt's in Entdecken).

![Der Shader-Tab von ZirtoCraft](shot:instance-shaders)
