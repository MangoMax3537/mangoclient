---
title: Logs and crashes
description: Read logs, find out why the game crashed, share a log.
---
The **Logs** tab of a profile lists three kinds:

- **Game**: Minecraft's logs from the profile's `logs` folder,
- **Crash**: crash reports from `crash-reports`,
- **Launcher**: what the launcher did for this profile (download, Java, launch). It is in the data folder under `logs/`, one file per profile, and is replaced on every run.

![The Logs tab: latest.log with Analyze, Export diagnostics and Upload to mclo.gs](shot:instance-logs)

## Share a log

**Upload to mclo.gs** uploads the log (at most 25,000 lines) and gives you a link to paste on Discord or in an issue. Nothing is uploaded until you choose it.

## Why did it crash?

After a crash, right-click the profile and choose **What happened?**, or **Analyze** in the Logs tab. The launcher reads the log and names likely causes with how sure it is, for example: wrong Java version, not enough memory, a mod for another Minecraft version, a missing dependency, a loader mismatch, two copies of one mod, a mixin failure, graphics driver or shader problems, a corrupt world, a full disk, or an expired session.

## Export diagnostics

**Export diagnostics** saves a zip of logs and settings for a bug report. Your home folder path, user name, tokens and logins are removed from it.
