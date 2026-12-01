# Design notes

These tokens are mirrored one to one in the Figma file and in `core/design`.

## Principles

- Monochrome first. One accent, used for state (today, now, over budget, pace), never for decoration.
- Dot-matrix for character, Geist for reading. If a number is the reason you opened the screen, it is dot-matrix. Everything else is Geist or Geist Mono.
- Instruments, not infographics. Charts are built from micrographic parts: ticks, segments, dots.
- Glass where things float. Only chrome that sits above scrolling content gets real blur.

## Colour

Dark (default):

- Background `#000000`
- Lucent fill: white at 7%, stroke white at 12%
- Hairline: white at 10%
- Text: white at 100%, 62%, 38%
- Unlit dot: white at 13%
- Accent: Nothing red `#D71921`, or wallpaper accent (system_accent1_300)

Light:

- Background `#F2F2F2`
- Lucent fill: white at 66%, stroke black at 8%
- Text: black at 100%, 60%, 38%
- Unlit dot: black at 10%
- Accent: Nothing red, or wallpaper accent (system_accent1_600)

## Type

- Title: Geist Regular 30/34, tracking -0.6
- Headline: Geist Medium 17/22
- Body: Geist Regular 15/20
- Body small: Geist Regular 13/18
- Label: Geist Mono Medium 11/14, uppercase, tracking +0.8
- Value: Geist Mono Regular 14/18
- Value large: Geist Mono Regular 20/24
- Dot display: 5x7 grid, dot at 80% of pitch. Hero pitch 7 to 9dp, tiles 4.2 to 4.6dp, badges 2.4dp.

## Shape and space

- 4dp grid, 16dp screen margins, 14dp between blocks, 20dp card padding.
- Cards 26dp radius, tiles 22dp, sheets and nav pill 32dp, chips and buttons fully round.
- Floating nav: 64dp pill, 16dp from the edges, 12dp above the gesture bar. The selected item becomes a white pill with its label.

## Micrographics

- SegmentMeter: thin rounded bars, gap 60% of bar width, optional full-height accent marker.
- DotRing: dots clockwise from 12 o'clock, leading dot in the accent.
- DotColumns: stacked LED columns, future columns dimmed to half.
- DotHeatmap: dot opacity 22% to 100% across five levels.
- DotPlot: one dot per sample with dashed guides, latest sample larger and in the accent.
- TickScale: 1dp ticks, majors full height, mono labels underneath.
