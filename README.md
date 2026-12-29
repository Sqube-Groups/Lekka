# Lekka

Attendance and wages for daily and monthly workers, on Android 8.0 and newer. For contractors, builders, farms, shops and homes. No ads, no account, no tracking, and no internet access. *Lekka* means "accounts" in Kannada.

<p>
<img src="play-store/assets/screenshots/1-attendance.png" width="24%" alt="Attendance of a day, marked with one tap for each worker">
<img src="play-store/assets/screenshots/2-account.png" width="24%" alt="Account of one worker with calendar and balance">
<img src="play-store/assets/screenshots/3-workers.png" width="24%" alt="All workers and what is to be paid to them">
<img src="play-store/assets/screenshots/5-kannada.png" width="24%" alt="The app in Kannada">
</p>

## What it does

- **Attendance in one tap:** present, half a day or absent. One button marks everyone who is left, with undo.
- **More when needed:** 1.5 or 2 days, overtime by the half hour, paid holidays.
- **The account is always ready:** wages by the day or by the month, advances, bonus, deductions, and what is still to be paid.
- **Settle:** pay the balance and, if the worker leaves, move the name to a separate list. The account stays.
- **A raise doesn't change the past:** choose from which day the new pay counts.
- **Several sites**, each with its own workers and register.
- **Slips and registers:** a slip on WhatsApp, as a message or PDF, the register of the month as a PDF, or a table for Excel.
- **Copy of everything** in one file, for a new phone.
- 11 languages: English, Kannada, Hindi, Telugu, Tamil, Malayalam, Marathi, Gujarati, Bengali, Punjabi and Odia. Light and dark.

The translations have not been reviewed by native speakers. Corrections are welcome: the texts are in `res/values-*/texts.xml`.

## Install

Download the APK from [Sqube apps](https://github.com/Sqube-Groups/apps), open it on your phone, and allow installing from that source when asked.

## How wages are worked out

- Daily: days × wage. Overtime: hours × hourly rate.
- Monthly: the salary is divided by the days of that month, by 30 or by 26, as you choose, and multiplied by the days marked. Paid holidays count as days. Days that are not marked don't, so mark weekly days off as a paid holiday if they are paid.
- Each month is rounded once to a whole rupee, not each day.

## Privacy

The app asks for no permissions and can't use the internet. What you write stays on the phone. Slips, registers and copies leave it only when you share them. If Android backup is on, Android may keep a copy in your own Google account, only when it can be encrypted with your screen lock.

## Build

You need JDK 17, Python 3 and Android SDK 36.

```sh
./gradlew assembleDebug
```

`python3 release.py` runs the tests and checks, then writes the signed bundle and APK to `play-store/artifacts`. It never uploads anything. The signing key stays outside the project, in `~/.android/lekka-signing`.

## Code

| File | Purpose |
| --- | --- |
| `Wages.java` | What days of work are worth |
| `Book.java` | Workers, days, money, accounts, and the copy |
| `Store.java` | Database on the phone |
| `Paper.java`, `Shared.java` | Slip, register, table, and handing them to other apps |
| `MainActivity.java`, `Forms.java` | Pages, and the ones that slide up |
| `Sheet.java`, `Ui.java`, `MarkView.java`, `Look.java` | Parts, signs, colours and font |
| `Text.java` | Money, numbers and phone numbers |

The font is Outfit, under the SIL Open Font License (`assets/outfit-OFL.txt`).

## Credits

Developed by [Sqube Groups](https://github.com/Sqube-Groups).

Contributor: Shreenidhi H D ([@ShreenidhiHD](https://github.com/ShreenidhiHD))
