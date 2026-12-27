# Before switching visibility

This checklist tracks publication decisions separately from successful Android builds.

- [ ] Choose project licensing terms and document who owns contributed code and artwork.
- [ ] Review redistribution and attribution for each model, native library, eSpeak NG data, voice token file and bundled SDK. Trace assets through prepare-model.sh, prepare-speech.sh and prepare-agent.py. Supply applicable notices and source materials before distributing publicly.
- [ ] Review provider requirements for attribution, production approval, rate limits and permission to include assets in exported movies.
- [ ] Review all branches, tags, history, releases, Actions logs and artifacts, issues and attachments for private data. The tracked-file check only examines the current checkout.
- [ ] Configure a private reporting channel, branch protections and Actions permissions. Confirm fresh-checkout CI succeeds.
- [ ] Follow TESTING.md on hardware. Check upgrade from the previous release, recording permissions, playback, export and linked media using test accounts.
- [ ] Verify signing identity, checksum and installation of the downloaded APK. Preserve the signing key separately. Confirm the chosen release and project visibility with the owner.
