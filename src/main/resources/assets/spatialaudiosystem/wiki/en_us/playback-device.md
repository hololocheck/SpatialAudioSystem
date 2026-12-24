---
title: Playback Device
id: playback-device
tags: [block, audio, playback]
---

# Playback Device

Plays a recording medium in the world. Right-click it to open it.

![](bws:spatialaudiosystem:wiki/screens/playback-device__en_us.png)

[[TOC]]

## Playing

Put a recording medium into the media slot and press the play button. The stop button stops it. Turn on the repeat button to play it until you stop it. Without it, the sound plays once, and one longer than 10 minutes stops at 10 minutes.

To play several media in order, use the [♪ Schedule](playback-device/schedule.md).

## How far the sound carries

Turn the wheel over the **playback range** to set it to 1 to 64 blocks. It starts at 64 and changes from the next playback. To set the shape of the area too, put a [Range Board](tools/range-board.md) into the range slot.

| Fade | No board with a range set | With one |
|---|---|---|
| On | Gets quieter with distance, silent outside the playback range | Gets quieter outside the board's range |
| Off | Gets quieter over 160 blocks | Heard only inside the board's range |

Turn on **Range** to see the frame of the board's range.

## Playing by redstone

A redstone signal plays the medium in the media slot. The sound plays to its end even when the signal goes off. A signal does not start the schedule.

The device can also send a signal as it plays. Set it up in [Redstone Output](playback-device/redstone.md).

## Name and access

- Whoever places the device is its owner. The owner can name it by pressing the name at the top. The [Sound Handy](tools/sound-handy.md) lists it by that name.
- The owner switches between public (green) and private (red) by pressing the face icon. While it is private, only the owner can open it.
