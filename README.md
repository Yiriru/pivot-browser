# Pivot Browser

**Pivot Browser** (`com.pivotbrowser.app`) is a lightweight native Android web browser whose entire UI—toolbar, menus, tab switcher, web content, and fullscreen video—rotates independently of the system screen orientation in 90° steps (`0°`, `90°`, `180°`, `270°`).

Designed for Android split-screen multitasking where you want one pane in landscape and the other in portrait.

## Features

- **Independent 90° Rotation**: Tap the rotate button to cycle `+90° CW`, or long-press it to pick `0°`, `90°`, `180°`, or `270°` directly.
- **Native Reflow & Touch Mapping**: Swaps measured width/height at `90°`/`270°` so websites naturally reflow, while Android's `RenderNode` pipeline handles hardware-accelerated rendering and touch/pinch-zoom matrix inversion.
- **All In-Layout Overlays**: Overflow menu, angle picker, tab switcher, and HTML5 fullscreen video all render inside `RotatableLayout` so nothing appears sideways.
- **Compact Auto-Hiding Toolbar**: Single top bar that smoothly hides on downward scroll and reveals on upward scroll, at the top of the page, or when editing the URL.
- **Multi-Tab & Session Restore**: Restores your open tabs on launch (defaulting to Google Search).
- **Multi-Window Support**: Open additional independent Pivot Browser windows side-by-side from the overflow menu (`New Window`).
- **Desktop Site Toggle**: Switch between mobile and desktop User-Agent per tab.

## Building

### GitHub Actions CI
Push this repository to GitHub (or trigger **Android CI** manually via `workflow_dispatch`). The workflow runs:

```bash
gradle testDebugUnitTest assembleDebug --stacktrace
```

and uploads `app-debug.apk` as a workflow artifact (`pivot-browser-debug-apk`).

### Local Build
Requires JDK 17, Android SDK (API 35), and Gradle 8.11.1+:

```bash
gradle testDebugUnitTest assembleDebug
```
