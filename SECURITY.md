# Security policy

## Supported versions

Only the latest [release](https://github.com/joaoeoneves/fintrack/releases/latest) receives fixes.

## Reporting a vulnerability

Please do not open a public issue for security problems. Report them privately through GitHub's
[private vulnerability reporting](https://github.com/joaoeoneves/fintrack/security/advisories/new) for this
repository, with steps to reproduce and the impact you see. You can expect an initial reply within a
week.

## Scope

In scope:

- [`firestore.rules`](firestore.rules): any way to read, write or delete another user's data, or to
  write data that bypasses the validation (field allowlists, types, ranges, category references).
- Handling of personal financial data on the device: guest data file, backup export and restore, CSV
  import.
- The release pipeline and signed APKs published on GitHub.

Out of scope: vulnerabilities in third-party services (Firebase, Google Sign-In) themselves, and issues
that require a rooted device or physical access to an unlocked phone.

## Verifying a release

Every APK on the releases page is signed with the same key. Its certificate's SHA-256 fingerprint is:

```
DC:37:A1:6A:CB:FF:2A:EB:24:09:0D:F5:2F:98:E7:D2:C5:F2:67:3B:8C:23:88:EF:E5:91:47:7E:E4:F5:ED:8A
```

An APK with any other certificate is not from this project: please report where you found it.

## Data and secrets

Each signed-in user's data lives under `users/{uid}/` in Firestore and is accessible only to that user.
Guest data stays on the device. The repository must never contain `google-services.json`, signing keys or
`local.properties`; if you find one, please report it as above.
