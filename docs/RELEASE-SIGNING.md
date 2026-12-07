# Android release signing

RublePlan uses its own Android release identity. Never commit the private JKS file, passwords, or encoded keystore material.

## GitHub Actions secrets

The release workflow reads these repository Actions secrets:

- `ANDROID_KEYSTORE_BASE64` — Base64-encoded contents of `RublePlan-Android-App.jks`
- `ANDROID_KEYSTORE_PASSWORD` — JKS store password
- `ANDROID_KEY_ALIAS` — `RublePlan-Android-App`
- `ANDROID_KEY_PASSWORD` — private-key password

The signed release task is skipped if any required secret is absent. Debug builds and unit tests remain independent of signing secrets.

## Certificate record

- Subject: `CN=RublePlan Android Release`
- Key: RSA 4096-bit
- Signature: SHA256withRSA
- Serial: `3D210D30`
- SHA-256 certificate fingerprint: `D0:FD:E9:9F:2D:AC:8D:9C:98:71:E6:A8:F5:75:86:A1:26:75:06:FC:14:0C:1A:E3:BB:00:EE:C3:8E:81:51`

The public certificate fingerprint is for identity verification. Keep the private keystore backed up securely and retain it for all future updates of this application. Do not regenerate the key for routine password rotation.

## Credential hygiene

If a keystore password has been pasted into a chat, issue tracker, shell transcript shared with others, or public repository, rotate the JKS store/key passwords locally and update the matching GitHub secrets. Re-encode the same JKS after password rotation; do not replace the signing key. Never print the new password or encoded keystore in CI logs.
