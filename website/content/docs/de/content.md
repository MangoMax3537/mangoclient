---
title: Mods und andere Inhalte
description: Auf Modrinth finden und installieren, aktualisieren, Mods an- und ausschalten und eigene Jars nutzen.
---
**Entdecken** durchsucht Modrinth nach Mods, Modpacks, Ressourcenpaketen, Shadern und Datenpaketen. Filtere nach Loader und Spielversion, sortiere nach Relevanz, Downloads oder Datum. Bei jedem Ergebnis steht, ob es auf dem Client, dem Server oder beiden gebraucht wird.

![Entdecken: Fabric API, Sodium, Iris Shaders und mehr mit Installieren-Buttons](shot:discover)

Klick ein Ergebnis an, um es zu öffnen: **Beschreibung** zeigt die ganze Seite, **Versionen** listet jede Datei. Klick auf einen Autor, um sein Profil und alle seine Projekte zu sehen.

![Ein Projekt in Entdecken: Fabric API mit Beschreibung und Versionen](shot:discover-project)

## Installieren

1. Wähle **Installieren**. Die Instanzauswahl listet deine Profile. Profile, die den Eintrag nicht aufnehmen können, bleiben sichtbar, aber abgeblendet, mit dem Grund: falscher Loader, falsche Spielversion, keine passende Version oder ein Inhaltstyp, den das Profil nicht unterstützt.
2. Braucht der Eintrag andere Mods, listet ein Plan sie auf. Pflicht-Abhängigkeiten sind angekreuzt und gesperrt; optionale werden nur installiert, wenn du sie ankreuzt; bereits vorhandene zeigen ihre Version. Konflikte erscheinen als Warnung.
3. Bestätige. Vorher wird nichts heruntergeladen.

## Die Inhalte eines Profils

Jedes Profil hat die Tabs **Mods**, **Shader**, **Ressourcenpakete** und **Datenpakete**. Mods stehen in einer Tabelle: Projekt, Version, Client- oder Serverseite und Aktionen. Wähl mehrere aus, um sie gemeinsam zu aktualisieren, zu aktivieren, zu deaktivieren oder zu löschen.

![Der Mods-Tab von ZirtoCraft: 42 Mods mit Versionen und Schaltern, ein Update verfügbar](shot:instance-mods)

- **Aktivieren und Deaktivieren** benennt die Datei mit oder ohne `.disabled` um. Eine Mod, die andere brauchen, wird zusammen mit diesen geschaltet, und der Launcher sagt das vorher.
- **Alle aktualisieren** zeigt zuerst jedes Update. Nichts ändert sich, bis du bestätigst; nimm bei einem Update den Haken raus, um es zu überspringen. Nicht mehr benötigte Abhängigkeiten bleiben installiert.
- Der Launcher sucht bei jedem Start still nach Mod-Updates.

## Deine eigenen Jars

Jars, die du selbst in den `mods`-Ordner des Profils kopierst, erscheinen nach **Neu laden** mit dem Tag **Lokale Datei**. Du kannst sie aktivieren, deaktivieren und löschen; aktualisiert werden sie nicht, weil der Launcher nicht weiß, woher sie stammen. **Ordner öffnen** öffnet den richtigen Ordner.

## Shader

Shaderpakete kommen in den Tab **Shader**. Zum Laufen brauchen sie eine Shader-Mod wie Iris; installiere sie über Entdecken in dasselbe Profil.

![Der Shader-Tab von ZirtoCraft: Bliss, BSL, Complementary Unbound und Photon](shot:instance-shaders)
