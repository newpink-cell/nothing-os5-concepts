# Nothing OS 5.0 Concepts: Money and Health

Two first-party app concepts for Nothing OS 5.0, built as real Android apps you can install on a Nothing phone.

Nothing OS 5.0 gave the system a new voice: Geist as the system typeface, dot-matrix kept for moments of character, the translucent Lucent material, a colour engine that follows your wallpaper, and hardware-inspired Micrographics. Two of the things people check most every day, their money and their body, still live in apps that look nothing like the rest of the phone. These concepts show what they could be if Nothing designed them.

These are working apps, not mockups. Money keeps a real ledger on your phone and can log payments from bank notifications. Health reads your steps, sleep, heart rate and water from Health Connect. Both start empty and offer sample data as an opt-in for demos.

This is an unofficial design concept by Yehia Seyam, made as a pitch. It is not affiliated with or endorsed by Nothing Technology.

## Try it

- Download `Money-*.apk` and `Health-*.apk` from the latest release: https://github.com/newpink-cell/nothing-os5-concepts/releases/latest
- Install on any phone running Android 12 or newer. Built and tuned for Nothing Phone (3a) on Nothing OS 5.0.
- Money: pick a currency, your payday and a budget, or explore with sample data. To auto-log payments, turn on Auto-log in Money's settings and allow notification access.
- Health: tap Connect Health Connect and allow the data you want. Steps come from any app that writes to Health Connect (Google Fit, Samsung Health, the CMF Watch or Nothing X app, Fitbit, Garmin and others). Or explore with sample data.
- Long-press your home screen and add the Money and Health widgets.
- Each push to `main` builds fresh APKs in GitHub Actions and captures every screen on an emulator, in dark and light mode, attached to the release.
- Both apps are signed with a public demo key kept in `keystore/` (password `android`), so newer builds install over older ones. It is not a release key.

## Screens

Captured on an Android emulator by CI on every build (dark mode shown, light mode is in the release too).

<p>
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-0-onboarding-dark.png" width="200" alt="Money onboarding">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-1-overview-dark.png" width="200" alt="Money overview">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-3-budgets-dark.png" width="200" alt="Money budgets">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-4-add-dark.png" width="200" alt="Money add payment">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-2-activity-dark.png" width="200" alt="Money activity">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/money-5-settings-dark.png" width="200" alt="Money settings">
</p>
<p>
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-0-connect-dark.png" width="200" alt="Health connect">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-1-today-dark.png" width="200" alt="Health today">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-2-sleep-dark.png" width="200" alt="Health sleep">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-3-heart-dark.png" width="200" alt="Health heart">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-4-trends-dark.png" width="200" alt="Health trends">
<img src="https://github.com/newpink-cell/nothing-os5-concepts/releases/latest/download/health-5-settings-dark.png" width="200" alt="Health settings">
</p>

The emulator has no real data, so CI captures the first-run screens and then turns on sample data.

## The apps

Money, a spending companion that runs on your pay cycle:

- Onboarding: currency, payday and a spending budget split across seven categories. Or start with sample data.
- Overview: spent this cycle in dot-matrix, a 48-segment meter with a red pace line, what you can spend per day to stay on budget, categories and recent payments. Step back through past cycles.
- Add and edit: a glass sheet with a dot-matrix amount, spending or income, category, note and date. Delete with undo.
- Activity: every entry grouped by day, with search and filters for spending, income, auto-logged and entries to review.
- Budgets: a dot ring for the whole cycle, a tile per category with its own budget, new categories, and recurring items like rent or salary that post themselves each month.
- Auto-log (optional): reads payment notifications from bank, wallet and SMS apps on the phone, logs the amount, guesses the category and skips one-time codes and balance messages. Payments in another currency are flagged for review. Each app can be switched off.
- Settings: currency, payday, accent, CSV export, sample data on or off, erase everything.
- Widget and shortcut: this cycle's spend and meter, with a + that opens the add sheet. Long-press the icon for Add payment.
- Storage: a SQLite database on the phone. No account, no network.

Health, a calm daily dashboard on top of Health Connect:

- Connect: explains what Health reads, then asks Health Connect for access. Every data type is optional and each screen handles the ones you skip.
- Today: steps on an 84-dot ring against your goal, distance, energy and exercise, steps by hour, heart and sleep tiles, and water you log by tapping glasses.
- Sleep: last night's time asleep, stages as micrographic lanes, the breakdown and the last seven nights. Sources without stages show time asleep only.
- Heart: the latest reading with a pulse dot when it is live, today as dots every 10 minutes, resting heart rate and time in zones.
- Trends: 12 weeks of daily steps as a dot heatmap against your goal, plus weekly steps, average sleep and resting heart rate with deltas.
- Water: glasses are written to Health Connect when allowed, and kept on the phone otherwise. Taking a glass back deletes only what Health wrote.
- Settings: step and water goals, glass size, accent, access status, a shortcut to Health Connect, today's sources, privacy and sample data.
- Widget: today's steps as a ring of dots, refreshed whenever you open Health.
- Privacy: reads only what you allow, writes only water, and has no internet permission.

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
- `app-money`: Money app, ledger, notification auto-log and widget.
- `app-health`: Health app, Health Connect gateway, privacy screen and widget.
- `.github/workflows/build.yml`: builds both APKs, publishes a release, and captures emulator screenshots.

## Design file

Figma: https://www.figma.com/design/QbSUJdYqa6X6Fhpu7buHSq

One page per app with tokens, screens and widgets.

## Credits

- Concept, design and code: Yehia Seyam.
- Geist and Geist Mono by Vercel, SIL Open Font License 1.1.
- Haze by Chris Banes, Apache 2.0.
- Health Connect Jetpack library by Google, Apache 2.0.
- Code is MIT licensed. Nothing, Nothing OS and Glyph are trademarks of Nothing Technology Limited.
