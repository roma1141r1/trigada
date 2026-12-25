**English** · [Русский](SECURITY.ru.md)

# Security

Send vulnerability reports privately to the developer using the email on the [website](https://roma1141r1.github.io/trigada/index-en.html). Include the app version, Android version and steps to reproduce with fictional data. Keep passwords, tokens, keys, enrollment requests, work logs and screenshots containing personal data out of public issues.

- All members receive the shared log, including names, employee IDs and job descriptions. Agree on cloud storage with your crew and employer before enabling sync.
- The local log lives in private app storage without separate file encryption. Root access can expose it. A signature identifies a device key. The administrator verifies the person.
- The cloud copy is encrypted. The administrator’s crew password has additional protection from a device key. Personal passwords and private keys stay out of cloud copies. Disconnecting sync leaves existing copies in place.
- Keep build secrets outside the repository. Use a dedicated signing key for production updates. Changing the key affects updates and Google client registration.
