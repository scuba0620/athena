<div align="center">

<img src="docs/images/banner.jpg" alt="Athena running on an unfolded phone, with the trigger buttons on the cover screen behind it">

<br><br>

**Play your PC games on a foldable, with bumpers and triggers on the back.**

<a href="https://github.com/scuba0620/athena/releases/latest/download/Athena.apk"><img src="https://img.shields.io/badge/Download_the_APK-000000?style=for-the-badge&logo=android&logoColor=white" alt="Download the APK"></a>
<a href="https://github.com/scuba0620/athena/releases/latest"><img src="https://img.shields.io/github/v/release/scuba0620/athena?style=for-the-badge&label=latest&labelColor=000000&color=5a5f6b" alt="Latest release"></a>
<a href="LICENSE.txt"><img src="https://img.shields.io/badge/license-GPLv3-5a5f6b?style=for-the-badge&labelColor=000000" alt="GPLv3 license"></a>

[Features](#features) · [Install](#install) · [What you need](#what-you-need) · [FAQ](#faq) · [Credits](#credits)

</div>

Athena streams games from your PC to your phone. Unfold it and the inner screen becomes a handheld console, while the cover screen, right where your index fingers rest, becomes LB, RB, LT and RT.

## Features

### Triggers on the back

<img src="docs/images/triggers.jpg" alt="The back of an unfolded phone, with RB, LB, RT and LT on its cover screen">

- **Rest, then slide.** Keep your fingers on the empty strip in the middle and slide down into a trigger or up into a bumper. Tapping works too.
- **Gradual pressure.** The further you slide into LT or RT, the harder it presses, so you can ease onto the throttle.
- **You can feel it.** Light ticks as you go deeper, a strong pulse at full press, and a shorter one for bumpers.
- **Yours to arrange.** Move and resize every button, swap sides, or make the triggers slide-only so you never press them by accident.

### A console on the inside

<img src="docs/images/colors.jpg" alt="The handheld layout in Pearl, Ocean, Obsidian, Coral and Midnight">

- **The game gets its own screen.** The picture sits above a full gamepad, so your thumbs never cover it.
- **Five colors:** Pearl, Ocean, Obsidian, Coral and Midnight.
- **Everything moves.** Put the sticks and buttons where your thumbs are.

### A full keyboard, one tap away

<img src="docs/images/keyboard.jpg" alt="The gamepad swapped for a full PC keyboard">

- **Swap the gamepad for a PC keyboard** with function keys, arrows, Ctrl, Alt and Win.
- **Shortcuts are easy with thumbs.** Tap Shift, Ctrl or Alt and it applies to the next key.

### Black glass and chrome

<img src="docs/images/home.jpg" alt="Athena's home screen, with a list of PCs on glass panels">

- **Redesigned from top to bottom,** with glass that bends what's behind it.
- **A menu that stays open** while you change settings in the middle of a game.
- **Built for foldables,** with layouts for both folded and unfolded.
- **Updates itself.** Athena tells you when there's a new build and downloads it for you.

It also has everything from Artemis: custom resolutions and bitrates, virtual displays, clipboard sync, trackpad modes and [plenty more](docs/ARTEMIS.md#features).

## Install

1. **On your PC,** install [Apollo](https://github.com/ClassicOldSong/Apollo) (recommended) or [Sunshine](https://github.com/LizardByte/Sunshine).
2. **On your phone,** download [Athena.apk](https://github.com/scuba0620/athena/releases/latest/download/Athena.apk) and open it. Android will ask you to allow installs from your browser.
3. **Open Athena,** pick your PC and enter the PIN it shows you on the PC.
4. **Turn on the good parts** in Settings, under On-screen Controls Settings: *Use cover screen as bumpers and triggers* and *Handheld layout*.

## What you need

| | |
|---|---|
| **Streaming** | A 64-bit ARM Android phone or tablet, and a PC running Apollo or Sunshine |
| **Handheld layout and keyboard** | A squarish screen, like the inside of a book-style foldable |
| **Cover screen triggers** | A book-style foldable with Android 14 or later that lets apps use both screens at once |

Athena is made for and used on a Galaxy Z Fold 7. Other foldables may work but haven't been tried.

## FAQ

**Is it on Google Play?**
No. Download it here, and it keeps itself up to date after that.

**Can I keep Artemis or Moonlight installed?**
Yes. Athena is a separate app and doesn't touch them.

**Do the triggers work in every game?**
They work like the triggers on a normal controller. Gradual pressure only matters where the game uses it, like gas and brakes.

**Is there an iPhone version?**
No, Athena is Android only.

## Building it yourself

You need Android Studio, the Android NDK and JDK 17.

```
git clone --recursive https://github.com/scuba0620/athena.git
cd athena
./gradlew assembleNonRoot_gameDebug
```

## Credits

Athena is a fork of [Artemis](https://github.com/ClassicOldSong/moonlight-android) by ClassicOldSong, which is a fork of [Moonlight for Android](https://github.com/moonlight-stream/moonlight-android) by Cameron Gutman, Diego Waxemberg, Aaron Neyer and Andrew Hennessy. The streaming is their work. [More about Artemis](docs/ARTEMIS.md).

Like both of them, it's free software under the [GPLv3](LICENSE.txt). The heading font is [Grenze Gotisch](https://github.com/Omnibus-Type/Grenze-Gotisch), under the SIL Open Font License.

<sub>The pictures are 3D renders of a made-up phone showing Athena's real layouts. The cover screen is brightened so you can read it. Some show gameplay from a game streamed with Athena, which belongs to its owners. Athena isn't affiliated with or endorsed by Samsung, Microsoft, Rockstar Games or any other company.</sub>
