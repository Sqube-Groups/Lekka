# Lekka 1.0: test report

30 December 2026. Android 16 emulator, 1080 × 2340, 16 KB pages.

| What | Result | How |
|---|---|---|
| Wages, accounts, copies, typing of money | PASS | 16 unit tests |
| Lint, signature, version, no permissions, bundle | PASS | `release.py` |
| Add a worker, mark, mark all, undo, 1.5 days, overtime | PASS | tapped through in the app |
| Give money, settle, worker has left | PASS | tapped through in the app, sums checked |
| Raise from today | PASS | only today's wage changed |
| Slip and register as PDF, table for Excel | PASS | English files opened, sums compared with the app |
| Save a copy | PASS | release version; the file equals the data that was opened |
| Open a copy, damaged copy | PASS | the damaged one is refused, nothing changes |
| All 11 languages: attendance, account, change a worker | PASS | looked at each; nothing cut off |
| Slip and register in Kannada and Hindi, slip in Malayalam | PASS | looked at |
| Dark, 150% text, on its side | PASS | looked at |
| Back, from a worker to the list to attendance and out | PASS | tapped through in the app |
| 150 workers with two years of days (about 1,10,000) | PASS | opens in about 1.4 seconds, 101 MB of memory |

Not tested yet: a real phone, slips and registers in the other languages, the translations by native speakers, Android 8 to 15, sending to WhatsApp (it is not on the emulator), TalkBack, and Android's own backup.
