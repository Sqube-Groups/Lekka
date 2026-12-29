# Lekka: Data safety answers

For **App content > Data safety**. Rules: [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469).

| Data | Sent to us or others by the app? | Evidence |
|---|---|---|
| Names, phone numbers, wages and attendance that the user types | No | Kept in a database on the phone (`Store.java`). There is no internet permission. |
| Slips, registers and copies | Only when the user shares them, to the app the user picks | `Forms.java`, `Shared.java` |
| Android backup | Kept by Android in the user's own Google account, only when it is encrypted | `res/xml/backup.xml` |

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | No |
