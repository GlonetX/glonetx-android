# Changelog

All notable changes to GlonetX Android are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [12.13.8] - 2026-12-12

### Changed

- Use a floating glass navigation bar, compact proxy cards, a connection list and clearer labels for external proxy and rule sources. Subscription cards show remaining data and time.
- Android release and prerelease APKs now use a new signing key. Older installations signed with the previous key require a fresh install. Export and verify a backup before uninstalling to avoid losing subscriptions and settings.
- Renamed the remaining project, native logging, and subscription user-agent identifiers to GlonetX.

### Fixed

- Return directly to the dashboard when tapping Home from Proxies or Settings.
- Request Clash-compatible subscriptions by default to retrieve groups, data quotas and expiry. Honor custom user agents and show the GLOBAL selector for URI-only subscriptions in rule mode.
- Display the latest latency test outcome and distinguish failed probes from untested nodes.
- Show one progress indicator for the subscription being updated, keeping card positions stable during batch updates.
- Center the connection animation on the power button, avoid replaying it on return, and reduce work during navigation, traffic updates and list filtering.
- Retry failed automatic app update checks after an hour without interrupting startup. Manual checks still report errors.
- Handle reserved node names, escaped Hysteria2 passwords, and IPv6 port hopping in URI subscriptions.
- Sync the Android kernel with mihomo Alpha through af0c8cd6, restore hotspot routing with private-network bypass and correct TUN error logging.
- Subscription updates now accept Base64-encoded proxy URI lists and convert them into a valid Clash configuration.
- Scoped service lint suppression for Room-generated code and added missing network-policy translations.
- Subscription updates now keep their progress animation visible until the background update finishes and refresh the list immediately afterwards.

## [12.13.0] - 2026-11-26

### Added

- Tailscale status, login, routing, and diagnostic support.
- Redesigned Compose dashboard with a global IP map by default, traffic chart, and subscription remaining-traffic/time cards.
- Proxy card/list views with column, density, sorting, flag, and selectable-group controls in a two-level options menu; card-only settings appear only in card view.
- Tabbed IP Quality screen with animated risk gauges, compact status indicators, and multi-source intelligence from Scamalytics, ProxyCheck, IP-API, ipwho.is, ipapi.co, and ipinfo.io.
- Network tools with outbound IP comparison, expanded international and domestic service probes, bundled brand logos, resolved server geolocation mapping, and DNS/network diagnostics.
- Structured kernel, network policy, configuration override, and backup settings pages.
- Encrypted backup and restore flows with WebDAV support, credential migration, and recovery journals.
- In-app update checks with signed APK checksum verification.
- Release signing certificate verification and stricter CI validation.

### Changed

- Continued migration from legacy Android Views to Jetpack Compose.
- Improved settings, profiles, connections, logs, external control, and quick-settings behavior.
- Compact bracketed IPv6 abbreviations on dashboard and quality cards.
- Updated application and core version reporting.

### Fixed

- VPN reconnect, consent, startup, and pending-settings handling.
- Restored API 23 compatibility for version-code reporting on the About screen.
- Profile import/update, file picking, logging, and subscription sharing issues.
- Backup restore recovery, data migration, and orphaned restore-data cleanup.
- Numerous dashboard, layout, localization, and stability fixes.

## [12.12.2] - 2026-10-30

### Added

- Initial Jetpack Compose interface migration.
- Encrypted backup handling and network privacy controls.

### Changed

- Updated settings and release signing infrastructure.

[Unreleased]: https://github.com/GlonetX/glonetx-android/compare/v12.12.2...HEAD
[12.13.0]: https://github.com/GlonetX/glonetx-android/compare/v12.12.2...v12.13.0
[12.12.2]: https://github.com/GlonetX/glonetx-android/releases/tag/v12.12.2
