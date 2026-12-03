# Payment Queue

A client-side Fabric mod for **Minecraft 1.21.11** that tracks `/pay` gambling: a session profit bar, a payment
queue box, and a settings screen. It only reads chat and shows information. It never sends money or commands for you.

Needs: Fabric Loader and Fabric API for 1.21.11.

## What it does

- **Session bar**: your net for the session (received minus sent), payment count, optional session time.
- **Payment queue box** (off by default): payments show up in the order they arrived, the current one is highlighted,
  finished ones are dimmed. Turn it on in Settings > Queue > Show queue box.
- **Keys** (Options > Controls > Key Binds > Payment Queue). Change them to whatever you like.
  - `]` next payment (finishes the current one and moves down the list)
  - `[` previous payment (steps back)
  - `\` open settings
  - unbound by default: clear queue, toggle queue box, reset session
- **Losing streak alert**: a banner after N payments sent in a row with nothing received in between.
- **History**: finished sessions (use "Reset session") are listed on the History tab.
- Your session, queue and history are saved, so restarting the game does not lose them.

## Getting the jar (no programming needed): let GitHub build it

1. Make a free account at https://github.com and click **New repository**. Any name, e.g. `payment-queue`. Create it.
2. On the empty repo page click **uploading an existing file**.
3. Unzip this project. Open the folder and select **everything inside it** (including the `.github` folder; on Mac
   press Cmd+Shift+. in Finder to show hidden folders). Drag it all into the browser, wait for the upload, then click
   **Commit changes**.
   - If you can't see a `.github` folder in the repo afterwards: **Add file > Create new file**, type
     `.github/workflows/build.yml` as the name, paste in the contents of `build.yml` from this download, commit.
4. Click the **Actions** tab (click "I understand my workflows, enable them" if asked). A run called **build**
   starts by itself. If it doesn't: build > **Run workflow**.
5. Wait 3 to 6 minutes for the green check. Open the run, scroll to **Artifacts**, download **PaymentQueue-jar**,
   unzip it. The file inside, `paymentqueue-1.0.0.jar`, is the mod.
6. Put that jar in your `.minecraft/mods` folder (the same one your other Fabric mods are in) and start 1.21.11.

If the run shows a red X, open it, click the failed step, and copy the red error text.

To build on your own computer instead: install JDK 21 or newer, then run `./gradlew build` in this folder
(`gradlew.bat build` on Windows). The jar appears in `build/libs/` (use the one **without** `-sources` in its name).

## Settings

Open with `\` (or rebind it). Everything saves as you click.

- **General**: tracking on/off, short (1.25M) or full (1,250,000) numbers, currency symbol, reset session, clear
  queue, reload the config file.
- **Bar** and **Queue**: on/off, screen position (9 anchors) plus X/Y offsets, scale, opacity, colors, which parts
  to show. Queue also has rows shown, what goes in the queue (incoming, outgoing or both), a minimum amount,
  finished rows, payment age.
- **Alerts**: losing streak alert on/off, how many in a row, how long it shows, where, color.
- **History**: current and past sessions.
- **Debug**: see "If payments don't show up" below.

Offsets are the distance from the edge the box is anchored to (from the middle for centered anchors).

## The config file

`.minecraft/config/paymentqueue.json` holds every setting and can be edited by hand (colors are `"#RRGGBB"`).
Use General > "Reload from disk" after editing, no restart needed. Your session and queue are stored in
`config/paymentqueue-data.json`.

The chat patterns that recognise payments are in the same file under `patterns`. They are regular expressions and
each one needs a `(?<player>...)` group and an `(?<amount>...)` group. Amounts like `1,250`, `2.5M`, `340K`, `1.5B`
are understood. The default patterns match:

    Steve paid you $1,000
    You paid Steve $1,000

## If payments don't show up

1. Settings > Debug > turn on **List unmatched pay lines**.
2. Send or receive a payment.
3. If a line appears there, it looks like a payment but doesn't match the patterns. Edit `patterns` in the config
   file to fit it (or send the line to whoever helps you with the mod).
4. If it appears with `[player chat]` in front, the server sends payments through the chat packet instead of as a
   system message. Those lines are deliberately never counted (anyone could type a fake one).
5. If nothing appears at all, the mod isn't seeing the message; check the mod is loaded (Mods list / the key
   category "Payment Queue" in Controls).

## Notes

- The "losing streak" counts payments *you sent* in a row without receiving one in between.
- Session net is always received minus sent, so as a casino host a positive number means you are up.
- All rights reserved by default; change `license` in `src/main/resources/fabric.mod.json` if you want to share it.
