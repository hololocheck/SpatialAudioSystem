---
title: Redstone Output
id: playback-device/redstone
tags: [audio, redstone, playback]
---

# Redstone Output

Sends a redstone signal as the [Playback Device](../playback-device.md) plays.

![](bws:spatialaudiosystem:wiki/screens/playback-device-redstone__en_us.png)

[[TOC]]

## Setting it up

1. Press the redstone button (the red frame) on the playback device's screen.
2. Turn on **Output** at the top right.
3. Press **+ Add Entry** to add a rule. There can be up to 16.
4. Turn the wheel over a rule's values to set them.

| Item | What it is |
|---|---|
| When | When the signal is sent |
| Power | 1 to 15 |
| Delay | How long the signal waits: up to 30 seconds, in steps of 0.5. With "Playing", it also goes off that much later |
| Length | How long a pulse lasts: up to 5 seconds, in steps of 0.1. Not used by "Playing" |
| Entry | "Any" sends it whatever plays. #1 to #16 send it for that entry of the [schedule](schedule.md) only |

The arrows on the left of a row change the order, and the trash button removes the rule.

## When

| When | The signal |
|---|---|
| Playing | Stays on while the device plays |
| On start | A pulse as a sound starts |
| On stop | A pulse when a sound is stopped before its end |
| On end | A pulse when a sound has played to its end |

The signal comes out of every face of the device. It is weak power, so put the parts right next to the device. When rules overlap, the strongest one counts. While the device sends a signal, it ignores the signals coming in.
