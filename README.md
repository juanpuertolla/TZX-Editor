# TZX Editor

**A cross-platform TZX tape file editor for the ZX Spectrum.**

TZX Editor is a modern application designed to inspect, edit and manage TZX tape files while preserving the original tape data.

Developed for retrocomputing enthusiasts, ZX Spectrum users, developers and software preservation projects.

![Version](https://img.shields.io/badge/version-1.0.0-blue)
![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20Linux%20%7C%20Android-green)
![Language](https://img.shields.io/badge/language-Kotlin-purple)
![Framework](https://img.shields.io/badge/framework-Compose%20Multiplatform-orange)

## Features

- Open and inspect TZX tape files.
- View detailed block information.
- Display ZX Spectrum header names.
- Add new TZX blocks.
- Delete and duplicate existing blocks.
- Move blocks up and down.
- Import selected blocks from other TZX files.
- Edit pause durations.
- Edit jump offsets.
- Edit text descriptions and messages.
- Edit archive information.
- Quick Save and Save As functionality.
- Light and dark themes.
- Preserve the original binary data of unmodified blocks.

## Design philosophy

ZX TZX Editor is designed to give users full control over the internal structure of their TZX files.

The application does not automatically correct or restrict jump offsets, loops or call sequences. This allows advanced users to create, modify and experiment with complex tape structures.

Unmodified blocks retain their original binary data, avoiding unnecessary changes to the source tape.

## Supported platforms

- Windows
- Linux
- Android

## Download

The latest available binaries can be downloaded from the [GitHub Releases](https://github.com/juanpuertolla/TZX-Editor/releases/latest) page.

## Installation

### Windows

Download the EXE or MSI installer and follow the installation instructions.

Alternatively, download the portable ZIP version, extract its contents and launch the application without installing it.

### Android

Download and install the APK from the Releases page.

### Linux

Linux support is provided through the desktop application. Prebuilt packages will be made available after further testing.

## Built with

- Kotlin
- Kotlin Multiplatform
- Compose Multiplatform
- Android Studio
- Gradle

The application shares its core functionality and user interface across desktop and Android platforms.

## Feedback

Bug reports, suggestions and feature requests are welcome.

Please use the [GitHub Issues](https://github.com/juanpuertolla/TZX-Editor/issues) section to report problems or suggest improvements.

## Acknowledgements

Dedicated to the ZX Spectrum community and everyone working to preserve the software and history of this legendary computer.

**Keeping the ZX Spectrum alive, one tape at a time.**