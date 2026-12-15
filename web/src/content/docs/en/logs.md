---
title: Logs and crashes
description: Read logs, find why the game crashed, share a log.
---
A profile's **Logs** tab has three kinds:

- **Game**: from the profile's `logs` folder.
- **Crash**: from `crash-reports`.
- **Launcher**: downloads, Java and launch for this profile. One file per profile in the data folder's `logs/`, replaced every run.

![The Logs tab with Analyze, Export diagnostics and Upload to mclo.gs](shot:instance-logs)

## Share a log

**Upload to mclo.gs** uploads the log (max 25,000 lines) and gives you a link for Discord or an issue. Nothing uploads until you click it.

## Why did it crash?

Right-click the profile, **What happened?**, or use **Analyze** in the Logs tab. It names likely causes and how sure it is: wrong Java, too little memory, a mod for another version, missing dependency, loader mismatch, duplicate mod, mixin failure, graphics driver or shader trouble, corrupt world, full disk, expired session.

## Export diagnostics

**Export diagnostics** saves a zip of logs and settings for bug reports, without your home path, user name, tokens or logins.
