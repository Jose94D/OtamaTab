# User manual

**OtamaTab** · guitar tabs and Guitar Pro files turned into Otamatone tabs
Document version: December 2026 · app 0.5.1 · Android 8.0 or newer

This manual explains how to use OtamaTab step by step: set up your Otamatone, open a song, listen to it, practise it and save it. The screenshots show the app in Spanish; with your phone in English, every button reads as named here. There is also a [Spanish version](MANUAL-USUARIO.md) of this manual.

---

## Contents

1. [What OtamaTab is](#1-what-otamatab-is)
2. [Install and update](#2-install-and-update)
3. [Before you start: calibrate and mark the stem](#3-before-you-start-calibrate-and-mark-the-stem)
4. [Type or paste a tab](#4-type-or-paste-a-tab)
5. [Open a Guitar Pro or MIDI file](#5-open-a-guitar-pro-or-midi-file)
6. [Read the Otamatone tab](#6-read-the-otamatone-tab)
7. [Listen and practise](#7-listen-and-practise)
8. [Play along](#8-play-along)
9. [Practice mode](#9-practice-mode)
10. [Save and My tabs](#10-save-and-my-tabs)
11. [Share and export](#11-share-and-export)
12. [Frequently asked questions](#12-frequently-asked-questions)
13. [Privacy](#13-privacy)

---

## 1. What OtamaTab is

The Otamatone has no frets or keys: the note depends on where you press the stem. That's why sheet music and guitar tabs don't work on it directly.

OtamaTab takes a guitar melody and tells you **where to stick marks on the stem** and **in which order to play them**. Each different note in the song is a numbered mark: **1** is the lowest (at the top, near the head) and the last one is the highest (at the bottom, near the face).

When it opens, a short animation builds the Otamatone and sings; tap it to skip.

The app has five screens in the bottom menu:

| Screen | What it's for |
|---|---|
| **Tab** | Type or open a song, see its marks, listen to it and practise it |
| **My tabs** | The songs you saved |
| **Tuner** | Find the exact spot of each mark on the stem |
| **Calibrate** | Tell the app which notes your Otamatone reaches |
| **About** | See the version, look for a newer one, choose the theme and open the website or the repository |

**Theme and language.** The app follows your phone: if it uses the dark theme, the app looks dark. To keep it one way, choose **Light** or **Dark** in **About → Theme**; **System** follows the phone again. The language follows the phone too: in Spanish it shows Spanish, and in any other language it shows English, with notes as C, D, E instead of Do, Re, Mi. From Android 13 you can choose a language just for OtamaTab in Settings → Apps → OtamaTab → Language. Shared tabs work between phones in Spanish and English.

## 2. Install and update

1. On your phone, go to [the latest version](https://github.com/Jose94D/OtamaTab/releases/latest) and download `OtamaTab.apk`.
2. Open it. The first time, Android asks you to allow "install unknown apps" for the browser or file app: allow it and go back.
3. Tap **Install**.

**To update**, you don't need to come back to GitHub. When you open the app, if there is a new version you'll see **"There is a new version"** with what's new:

1. Tap **Update**. The app downloads the new version.
2. The first time, Android says it can't install apps from this source: tap **Settings**, turn on **Allow from this source** and go back.
3. Tap **Update** in Android's prompt. If Google Play Protect shows up, it's because the app doesn't come from the Play Store: choose **More details → Install without scanning**, or let it scan the app.

**Later** closes the notice and doesn't ask again about that version for a day. If an even newer version comes out, it tells you right away. Without internet nothing shows up.

To check whenever you like, open **About**: it shows the version you have and, if there is a newer one, the **Update** button.

You can also update by hand, installing the new `.apk` over the old one: your tabs, tempos and calibration are kept. Don't uninstall the app first, because uninstalling deletes everything you saved. If you're going to uninstall it or change phones, make a backup first (see [Save and My tabs](#10-save-and-my-tabs)).

## 3. Before you start: calibrate and mark the stem

Do this once, with the Otamatone on and somewhere quiet. The app will ask for permission to use the microphone: without it, it can't hear you.

### 3.1 Calibrate

<img src="capturas/calibrar.png" width="230" align="right" alt="Calibrate screen with the Low, Mid or High switch, the Top and Bottom steps, the note heard and the low and high note settings">

Every Otamatone sounds a little different. Calibrating tells the app which are your lowest and highest notes.

1. Open **Calibrate** and choose the same position your Otamatone's switch is in: **Low**, **Mid** or **High**.
2. **Top:** press the stem next to the head (the lowest note). When the **I hear** strip shows the note, tap **Use** in the **Low** row.
3. **Bottom:** press near the face (the highest note) and tap **Use** in the **High** row.
4. If a note isn't right, adjust it with **−** and **+**.
5. Tap **Save**.

Repeat with the other positions you use: each one keeps its own calibration. Until you measure it, the app uses an approximate range:

| Position | Approximate range |
|---|---|
| **Low** | A#1 to C4 |
| **Mid** | G#3 to B5 |
| **High** | A#5 to A#7 |

**Default** goes back to the approximate range of the chosen position. The range in use is always shown at the top right of the Tab screen; tap it to go back to Calibrate.

<br clear="right">

### 3.2 Stick the marks on with the Tuner

<img src="capturas/afinador.png" width="230" align="right" alt="Tuner screen with the marks at the top, the target note and the low-to-high meter">

With a song open in Tab, the Tuner guides you to each mark:

1. Open **Tuner**. The song's marks are at the top.
2. Press the stem and listen to what the app says:
   - **Move your finger up a bit:** towards the head.
   - **Move your finger down a bit:** towards the face.
   - **In tune!** and the face smiles: stick a piece of tape there and write the number on it.
3. By default the app follows the mark closest to what you play. To work on one mark, tap it at the top; tap it again to go back to automatic.

Use paper tape or small stickers: they come off without damaging the stem and you can change them for each song.

### 3.3 Printable template

If you'd rather start from a paper guide, tap the stem drawn in **Tab** to open **Marks on the stem**. There, choose **Classic** or **Deluxe** and tap **Print template**. Android's print screen opens, which can also save a PDF.

1. Print at actual size (100 %, not fit to page). The line at the top of the sheet must measure 5 cm.
2. Cut out the strip. It's as long as the black part of the stem.
3. Hold it next to the stem, with its top edge at the top end (near the tail), and stick each mark on its line.
4. Check each mark with the Tuner. The template comes from your calibration and from the official Otamatone practice sheets, but every unit, and its batteries, sounds a little different.

High notes sit closer together: about 10 mm apart at the top and about 2 or 3 mm apart at the bottom, near the face.

<br clear="right">

## 4. Type or paste a tab

The card at the top of **Tab** gathers everything that prepares the song: the text, open, save, share, the switch and the key. Tap it to open or fold it; folded, it shows the name and a summary ("Mid · 6 marks · 12 bars"). With no song, it shows open.

The text box takes tabs written like this, separated by spaces:

| You type | It means |
|---|---|
| `e3`, `B1`, `G0` | A note: the string and the fret. The strings are `E A D G B e`; lowercase `e` is the highest |
| `-` | Holds the previous note one beat longer (`---` = three beats) |
| `.` | One beat of rest (`...` = three) |
| `G7h`, `G7/`, `G7b`, `G7~`, `G7o` | An ornament, stuck to the note: tied to the next one, slide to the next one, bend, vibrato and open the mouth. They can be combined (`G7b~`) |
| `\|` | End of bar |
| `# Chorus` | On a line of its own: starts a section called "Chorus" |
| `// text` | On a line of its own: a comment the app ignores |
| `// bar 18` | On a line of its own: what follows is bar 18 of the song. Useful when the tab starts later or jumps back |

Example:

```text
# Verse
e0 e0 e1 e3 | e3 e1 e0 B3 | B1 B1 B3 e0 | e0 - B3 B3 -
```

The Otamatone tab shows up below right away. If something can't be read, the app tells you which word to check.

### 4.1 Paste a tab from the web

You can also paste the common six-line tabs you see on tab websites:

```text
e|-------0-----|
B|---1-------1-|
G|-2---2-------|
D|-------------|
A|-0-----------|
E|-------------|
```

The app turns them into the format above by itself:

- **Chords:** of a chord, the highest note stays, which is usually the melody.
- **Rhythm:** it's almost never written, so the app works it out from the spacing between the numbers. Check the `-` and fix them if needed.
- **Ornaments:** `h` and `p` (tied), `/`, `\` and `s` (slide), `b` (bend) and `~` (vibrato) are understood.
- **Sections:** lines like `[Chorus]` become sections.
- **Other lines:** lyrics and chord names are removed.
- **Tuning:** the letter at the start of each line says how that string is tuned, for example `D|` in Drop D or `Eb|` half a step down. Lines without a letter are read as standard tuning.

## 5. Open a Guitar Pro or MIDI file

<img src="capturas/importar.png" width="230" align="right" alt="Dialog to choose the instrument of a Guitar Pro file, with how many notes each one has and the voice and chord options">

OtamaTab opens Guitar Pro 3, 4, 5, 6 and 7/8 files (`.gp3`, `.gp4`, `.gp5`, `.gpx`, `.gp`) and MIDI files (`.mid`).

1. In **Tab**, open the top card and tap **Open file**. A window reminds you which files work; tap **Choose file** and find it.
2. If it has several instruments, choose the one you want to play. Under each one you see how many notes it has and whether it has chords or several voices. Drums don't show up.
3. Options that may appear:
   - **Voice:** some instruments have two melodies at once; choose which one to follow.
   - **In chords, play the… High / Low:** the Otamatone plays one note at a time, so it keeps one note of each chord. The high one is usually the melody.

The app takes the song's real tempo, the tuning, the capo and the file's sections (Intro, Chorus…), which become parts to practise.

**In a MIDI file**, each track (and each channel within a track) is an instrument; channel 10, the drums, doesn't show up. Notes recorded by playing, which never land exactly on the beat, are fitted to the nearest rhythm beat by beat: swing and triplets stay triplets, and straight notes become eighths or sixteenths. The MIDI's markers become sections. A MIDI file has no strings or ornaments: the app writes each note on the highest string that reaches it, and there are no repeats to follow because the MIDI already holds the whole song.

**From another app.** You can also tap the file in WhatsApp, email or Downloads and choose OtamaTab, or use **Share → OtamaTab**. A `.gpx` can also be a GPS track: in that case the app tells you it isn't a Guitar Pro file.

**Repeats.** The bars between repeat signs are played as many times as the file says, and each alternate ending sounds only on its own pass. Repeated bars keep their number, so the tab can go from bar 8 back to 1. In the parts, a repeated stretch appears once. Repeats inside other repeats and the *D.C.* (from the start), *D.S.* (from the sign), *al Coda* and *al Fine* jumps are followed too, the way Guitar Pro plays them.

If the instrument comes in later, the app skips the silent bars at the start but keeps the file's numbers: if it comes in at bar 18, the tab starts at 18.

If the tab you had open isn't saved, the app asks whether to save it before replacing it. The same happens when you open another one from **My tabs** or make a new one.

After importing, the card folds. To see or change the tab's text, open it and tap **Edit**.

<br clear="right">

## 6. Read the Otamatone tab

<img src="capturas/tab.png" width="230" align="right" alt="Tab screen with the folded song, the parts, the stem in a strip, the tab in rows of two bars and the listen bar at the bottom">

**The stem** lies flat in a strip, with the marks and their note (for example, *1 = C5*): low on the left and high on the right. Tap it to see it whole and upright, with the name of every note.

**The tab** is the song written with the mark numbers:

- **Circle with a number:** press that mark.
- **Height:** the lower the circle, the higher the note, just like on the stem. The grey line joins the notes so you can follow the movement.
- **Coloured bar after the circle:** hold the note; the longer the bar, the longer you hold it.
- **Ornaments**, when the song has them. **Listen** plays them too, so you hear how they sound. The top card, open, reminds you what each one means:
  - **Curve** to the next note: tied. Move to the other mark without cutting the sound.
  - **Thick line** to the next note: slide your finger along the stem without letting go.
  - **Arrow down:** bend. Move your finger a little down towards the face, so the note rises.
  - **Wave:** vibrato. Rock your finger from side to side while it sounds.
  - **Orange circle** at the bottom right: open the Otamatone's mouth on that note (the "wah"). You add this sign yourself: **press and hold a note** to add or remove it. It's written in the tab as `o` and saved with it.
- **Grey dash:** a rest. **"rest · 4 bars"**: several bars in a row without playing.
- **Vertical line:** end of bar. The number below is the bar, and the one playing lights up.

**Line** shows the song in a single row that scrolls sideways. **Rows** shows it in lines of two bars, with the name of each section; a bar with many notes takes the whole line.

With 10 marks or more, the heights get close together. Choose a part: only the marks it uses are drawn.

**Switch**, in the top card, tells you which position to put your Otamatone's switch in. The **★** marks the best one for the song: almost always **Mid**, and **Low** if it's written very low, like a bass line. It only recommends another one if fewer notes get lost there. If you're using another position, a notice says so even with the card folded, and **Switch** moves you to the recommended one. The marks are worked out again, so stick them on again with the Tuner.

**Key adjustment.** The app moves the song by octaves into your calibrated range. If it still doesn't fit, it raises or lowers it by just enough semitones; the open card says how many. The guitar tab you wrote doesn't change.

**Key − / +**, also in the card, raises or lowers the whole song a semitone. Use it if the marks end up too close together, too high or too low. The change is saved with the tab.

**Easy version**, in the same card, cuts the song down to just 6 marks: the most played ones. Each note without a mark moves to the nearest mark, so the melody changes a little, but there's less to learn. It's saved with each tab, as a `// easy version` line at the start of the text; turn the switch off to go back to the full song.

If you see the notice *"The melody is wider than your calibrated range"*, some notes don't fit your Otamatone: try another voice, the low note of the chords, or practise just one part.

<br clear="right">

## 7. Listen and practise

The bottom bar is always in view: back to the start, listen, tempo and **Settings**, where Loop, Metronome, Melody and the speed are.

- **Listen** (▶) plays the song with an Otamatone-like sound. The note playing grows in the tab and on the stem, and the tab moves along by itself. **Pause** (❚❚) stops it right there and the next tap carries on from that note.
- **Start from a note:** tap any note in the tab and Listen, or Play along, starts from there. If the song is already playing, it jumps to that note. The button with the back arrow goes back to the start. With Loop, only the first pass starts at your note.
- Before it starts, a **count-in** of four beats sounds: the button shows 4, 3, 2, 1.
- **BPM − / +** changes the tempo; saved tabs remember theirs.
- **Parts:** above the stem, choose **All** or a part (a section, or groups of 4 bars if the tab has no sections). A section longer than 8 bars is split into even pieces: a 12-bar chorus shows up as **Chorus 1** and **Chorus 2**, of 6 bars each. Listen plays only that part.
- **Loop** repeats the part non-stop, ideal for a hard passage. The count-in sounds only the first time.
- **Metronome** adds a click on every beat.
- **Melody** off stops the guide from sounding, but the tab keeps moving: so you play over it, with the metronome if you like.
- **50% / 75% / 100%** slows it down without changing the pitch.

One way to practise: choose a part, put it on **Loop** at **50%**, listen to it a couple of times, turn **Melody** off and play it yourself. Go up to 75% and then 100%.

## 8. Play along

**Play along** makes the tab wait for you: it highlights the note to play, listens to your Otamatone through the microphone and only moves on when you play the right note. Above the bottom bar it says which mark to play ("Play mark 3 (E5)").

- Play each note clearly and without rushing; the app needs to hear it for a moment.
- If the song repeats a note, let go of the stem between one and the next.
- **Stop** leaves the mode. It works best somewhere quiet with the phone close to the Otamatone.

## 9. Practice mode

Tap **Practice**, the yellow button above the tab, for a landscape screen made for playing with the phone propped up:

- In the header, **‹** on the left goes back to the normal screen, **Play along** makes the tab wait for you, and on the right you change part with **‹** and **›**.
- Below, the stem lying flat with the marks; the one playing grows.
- In the middle, the current part.
- At the bottom, the same controls: Listen, BPM, Loop, Metronome, Melody and speed.

<img src="capturas/modo-practica.png" width="600" alt="Practice mode in landscape, with the stem lying flat at the top, the Chorus part in the middle and the controls at the bottom">

## 10. Save and My tabs

<img src="capturas/mis-tabs.png" width="230" align="right" alt="My tabs screen with the search box, Recent or A–Z order and three saved tabs">

- In **Tab**, open the top card, tap **Save**, type a name and confirm. The tab and its tempo are saved. If you use a name that already exists, it replaces it.
- **My tabs** holds everything you saved. Each card shows how many marks it uses, from which note to which note, and its tempo.
  - **Search by name…** filters as you type, ignoring case and accents: "cancion" finds "Canción".
  - **Recent** puts what you saved last first; **A–Z**, in alphabetical order.
  - Tap a card to open it in Tab.
  - The round button with the share icon sends that tab without opening it (see [Share and export](#11-share-and-export)).
  - **Press and hold** a card to **Rename** or **Delete** it. Renaming keeps the tempo and the date; deleting asks for confirmation and can't be undone.
  - **New** opens an empty tab.
- **Back up** saves all your tabs, with their tempo, to a `.json` file wherever you choose (Downloads, Drive…). **Restore** opens that file and adds the tabs again, on this phone or another. If you already have a tab with the same name, it's replaced by the one in the backup; the others aren't touched.

<br clear="right">

## 11. Share and export

<img src="capturas/compartir.png" width="230" align="right" alt="Android share menu to send the tab to other apps">

In **Tab**, open the top card: the following buttons are there. You can also share a saved tab straight from its card in **My tabs**.

- **Share:** sends the tab as text through WhatsApp, email, Drive or any app. The message has the name, the tempo, the marks, the Otamatone tab and, at the end, the guitar tab.
- **Export .txt:** saves that same text as a file on the phone.

**Whoever gets the message can paste it whole** into the Tab screen's box: the app ignores the lines that start with `//`, opens the song and takes the tempo the message carries.

<br clear="right">

## 12. Frequently asked questions

**Do I need internet?**
No. Only to download the app and for the new-version notice.

**Why does the song sound in a different octave from the original?**
The app moves the melody by whole octaves so it sits in the middle of what your Otamatone reaches. It's still the same song in the same key, unless the app tells you it had to raise or lower it to fit.

**My marks are too close together.**
High notes sit closer together on the stem. Use **Key −** a few times to lower the song, or try another switch position.

**Does the screen turn off while I play?**
No, not while the song plays, in Play along or in practice mode. The rest of the time it turns off as usual.

**The Tuner or Play along can't hear me.**
Check that OtamaTab has microphone permission (Android Settings → Apps → OtamaTab → Permissions), turn the Otamatone's volume up and move away from noise.

**Opening a Guitar Pro file says it's damaged.**
Open it in Guitar Pro (or a compatible program) and save it again as `.gp` or `.gp5`.

**Is the imported rhythm exact?**
Yes, for eighths, sixteenths, thirty-seconds and triplets (mixed too). Only very rare figures, like thirty-second triplets, are rounded to the nearest note. If a song has triplets, its long notes are drawn with shorter bars: the relative length is still right.

**Can I use it with another instrument?**
It works for any fretless instrument you can stick marks on, but the calibration and the sound are made for the Otamatone.

## 13. Privacy

- The app has no accounts and sends none of your data anywhere. The internet is only used to ask GitHub whether there's a new version and to download it if you agree.
- The microphone is only used in Tuner, Calibrate and Play along. The sound is analysed on the spot and never recorded.
- Guitar Pro files are opened with Android's file picker: the app only sees the file you choose.
- Your tabs and calibration are stored on the phone and are deleted if you uninstall the app. The backup is a file you keep yourself, wherever you choose.
