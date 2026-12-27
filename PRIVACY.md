# Data in PrismCut

Projects, edit history, imported downloads and recorded takes use local storage. Projects can reference original media outside app storage. Keep those originals accessible. Android app backup is disabled. Clearing app data can remove projects, voices and settings. Copies exported to another location must be managed separately.

Camera and microphone access support recording. Audio-only needs the microphone. Silent video needs the camera. The teleprompter displays the supplied script locally.

## Optional network features

- Stock, sound and font browsers contact the selected service and media hosts. Searches can disclose terms, asset IDs, IP address and account usage. The stock browser caches some search results locally. Linked GIFs contact GIPHY during project playback and export.
- Provider credentials saved through AgentKey are encrypted using Android Keystore keys. Enter credentials on each device. Never include them in a bug report.
- Model downloads contact external hosts. Local inference uses device resources. System speech engines can have their own network settings.
- The optional Gemini assistant sends prompts and editing context to Google. Treat project names, captions and tool results as potentially sensitive. Check the selected model and billing settings before use.
- Saving to a cloud document provider such as Drive transfers the chosen file under that provider's account and sharing settings. Portable archives may include media. Review the destination before saving.

For confidential work use local files, avoid connected tools and check every project's linked sources. Review exported diagnostics for personal information before sharing.
