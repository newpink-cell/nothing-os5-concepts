# Nothing OS 5.0 Concepts: Money and Health

Two first-party app concepts for Nothing OS 5.0, built as real Android apps you can install on a Nothing phone.

Nothing OS 5.0 gave the system a new voice: Geist as the system typeface, dot-matrix kept for moments of character, the translucent Lucent material, a colour engine that follows your wallpaper, and hardware-inspired Micrographics. Two of the things people check most every day, their money and their body, still live in apps that look nothing like the rest of the phone. These concepts show what they could be if Nothing designed them.

This is an unofficial design concept by Yehia Seyam, made as a pitch. It is not affiliated with or endorsed by Nothing Technology. All data in the apps is generated demo data.

## Try it

- Download `Money-*.apk` and `Health-*.apk` from the latest release: https://github.com/newpink-cell/nothing-os5-concepts/releases/latest
- Install on any phone running Android 12 or newer. Built and tuned for Nothing Phone (3a) on Nothing OS 5.0.
- Long-press your home screen and add the Money and Health widgets.
- Each push to `main` builds fresh APKs in GitHub Actions and captures every screen on an emulator, in dark and light mode, attached to the release.
- Both apps are signed with a public demo key kept in `keystore/` (password `android`), so newer builds install over older ones. It is not a release key.

## Screens

Captured on an Android emulator by CI on every build (dark mode shown, light mode is in the release too).

<p>
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-1-overview-dark.png" width="200" alt="Money overview">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-3-budgets-dark.png" width="200" alt="Money budgets">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-4-add-dark.png" width="200" alt="Money add payment">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-2-activity-dark.png" width="200" alt="Money activity">
</p>
<p>
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-1-today-dark.png" width="200" alt="Health today">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-2-sleep-dark.png" width="200" alt="Health sleep">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-3-heart-dark.png" width="200" alt="Health heart">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-4-trends-dark.png" width="200" alt="Health trends">
</p>

## The apps

Money, a spending companion that runs on your pay cycle (18th to 17th):

- Overview: spent this cycle in dot-matrix with pence in mono, a 48-segment pace meter with a red pace line, daily spend as LED columns, today and no-spend tiles, categories and recent payments.
- Activity: every payment grouped by day, with search and category filters.
- Budgets: a 72-dot ring for the whole cycle and a dot ring per category, red when you go over.
- Add payment: a glass sheet with a dot-matrix amount display, blinking red cursor and a mono keypad.
- 2x2 widget: today's spend and the cycle meter.

Health, a calm daily dashboard:

- Today: steps on an 84-dot ring (Glyph Matrix style), distance, energy and active minutes, steps by hour, heart and sleep tiles, and tap-to-log water.
- Sleep: hours asleep, a stage hypnogram drawn as micrographic lanes, the breakdown and a week of nights.
- Heart: current BPM with a live pulse dot, the day plotted as individual dots every 10 minutes, and time in zones.
- Trends: a 12-week activity heatmap in dots and weekly averages with deltas.
- 2x2 widget: a ring of dots around today's steps.

## How the 5.0 language is applied

- Type: Geist for everything you read, Geist Mono for labels, values and units. Dot-matrix is only used for hero numbers, as 5.0 does.
- Dot-matrix: a custom 5x7 LED face (`DotText`) with round dots and optional unlit cells, so numbers read like the Glyph Matrix. The same glyph table drives the app, the Figma file, the launcher icons and the widgets.
- Lucent: the floating navigation pill and every sheet use a real backdrop blur over the scrolling content (via Haze). Cards are translucent with a hairline edge on a soft field.
- Colour engine: monochrome first with one accent. Settings switches between Nothing red and an accent pulled from the wallpaper through Android's system palette.
- Micrographics: segment meters, tick scales, dot columns, dot rings, a dot heatmap and dot plots. Every chart in both apps is built from these instruments.

See `DESIGN.md` for tokens and component notes.

## Build it yourself

Requires JDK 17 and the Android SDK (API 35).

```
./gradlew :app-money:assembleRelease :app-health:assembleRelease
```

Project layout:

- `core/design`: tokens, Geist fonts, `DotText`, Lucent surfaces, Micrographics, navigation and sheets. Shared by both apps.
- `app-money`: Money app and widget.
- `app-health`: Health app and widget.
- `.github/workflows/build.yml`: builds both APKs, publishes a release, and captures emulator screenshots.

## Design file

Figma: https://www.figma.com/design/QbSUJdYqa6X6Fhpu7buHSq

One page per app with tokens, screens and widgets.

## Credits

- Concept, design and code: Yehia Seyam.
- Geist and Geist Mono by Vercel, SIL Open Font License 1.1.
- Haze by Chris Banes, Apache 2.0.
- Code is MIT licensed. Nothing, Nothing OS and Glyph are trademarks of Nothing Technology Limited.
