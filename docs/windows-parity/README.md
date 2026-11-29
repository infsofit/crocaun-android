# Windows ↔ Android parity notes

This folder is a coordination note for the parallel Android and Windows work. It lives only in `crocaun-android`; the Windows repository is not changed by anything in this document. These are observations and proposals for review, not instructions to change Windows behavior. The existing Windows client remains the functional and protocol reference while Android catches up. Keep platform-specific UI/storage differences local to Android unless both maintainers agree otherwise.

## Current compatibility map

| Area | Current Android behavior | Coordination note |
|---|---|---|
| Croc file transfer | Uses shared Go Croc core with Crocaun race patch and Windows-compatible password/relay mapping. Send completes when Croc reports `TypeFinished` from its peer, not merely after it connects to a relay. Android text mode stages Windows' reserved `crocau-text.txt` sidecar and removes it from the normal received-file list. | Preserve wire behavior. Test text-only and text+files both directions, and verify final on-disk receiver output on devices. Do not claim the final save path without checking it. |
| Croc password length | Android UI enforces 3 Unicode code points, matching inspected Windows Send/Receive UI. Windows checkout inspected during this parity review showed minimum 3; no Windows code was changed. | The user's Windows binary may differ from the inspected checkout; if a device test contradicts this, record its version/commit and reconcile without editing Windows here. |
| Croc peer discovery | UDP `29008`, `CROCAU1?` / `CROCAU1!`; Android enumerates active IPv4 interfaces and narrows networks broader than `/22` to a local `/24`. Windows `planScanPort` also scans active IPv4 interfaces and narrows wider networks to `/24`. | No packet/port change proposed. Android now lists interface/subnet scope and accepts a manual `IPv4[:port]` relay (default `29009`, matching Windows' parser). System route selection does not prove that a Magisk ZeroTier interface is usable; verify its route/firewall and UDP reachability on-device. Never scan all `172.*`. |
| LAN chat | TCP `29014`; room/message framing follows the Windows LAN-chat protocol. | Keep Windows as the protocol reference. Mark any deliberate Android-only deviations here before implementing them. |
| LAN-chat discovery | UDP `29015`, `CROCAUCHAT1?` / `CROCAUCHAT1!`; Android includes a responder. | Match the existing packet format; real-device discovery and connection tests are still required. |
| Internet/Nostr chat | Not implemented in Android. | Do not invent a parallel protocol. First document the Windows identity, event, history, and attachment behavior, then port it. |
| Proxy | No functional Android proxy settings/routing yet. | Do not add a cosmetic toggle. Map Windows proxy semantics to Android-supported network paths before implementation. |
| Transfer logging and secrets | Android stores the latest transfer passwords encrypted by Android Keystore, keeps per-launch Send/Receive logs, and has an explicit cumulative log. Windows UI's transfer log is a current-operation string/copy surface; inspected source did not show a permanent cumulative transfer log. | This is requested Android platform storage behavior, not a protocol change. Windows is unchanged. Verify copy/save/clear and secret redaction in device tests. |
| Chat history after restart | Encrypted chat frames are stored locally. The Android room metadata catalog stores only room IDs/labels; password is not stored. History UI asks for the original password to reopen/decrypt a saved room. | Sync/encryption behavior is unchanged. Confirm that old messages render after exact-password re-entry and wrong passwords do not expose/create a false history. No Windows changes requested. |

## Open parity decisions / review requests

1. **Sending directory trees:** Android currently stages selected folders recursively but Croc sends the contained files as a flat list, so source subfolder structure is not preserved. Recommendation: do not change Windows for Android's current limitation; first confirm the Windows behavior and make Android adapt to it, or agree on an explicit shared archive/relative-path representation before changing either side.
2. **Discovery and LAN chat:** current packet formats and ports are recorded above from the inspected Windows-compatible implementation. No packet or port change is requested. Please flag any Windows-side format changes early so the Android client can follow the same protocol.
3. **Unverified Android features:** SAF providers, manual filesystem paths, receive auto-save, ZIP extraction, Android chat discovery, Croc text sidecar, password vault, and saved-room restoration need real Android↔Windows/device testing. Treat them as experimental until that test is done; do not infer Windows incompatibility from missing device validation.
4. **Internet chat and proxy:** both remain Android ToDo items. Windows-side behavior should be documented as the source of truth before Android implementation begins; this note does not request Windows work or commit either platform to an implementation plan.

## Lightweight sync convention

When a cross-platform discrepancy appears, record: (a) Windows behavior and source/version, (b) Android behavior, (c) wire/data compatibility impact, (d) the smallest Android-side fix, and (e) whether a Windows change is actually required. Mark a decision **Agreed** only after the Windows maintainer reviews it. Keep this page concise and update it when an agreement or verified behavior changes.
