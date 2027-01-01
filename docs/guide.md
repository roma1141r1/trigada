**English** · [Русский](guide.ru.md)

# Using Trigada

## First launch

Choose **System default**, **Русский** or **English**. System default uses Russian on Russian-language phones and English elsewhere. Change this later under **Settings → Language**. Dictation follows the selected language.

1. Turn on Bluetooth and grant Nearby devices access. Allow notifications and exact alarms for shift alerts.
2. Select **Create crew** on one phone. The administrator sets separate personal and crew passwords of at least eight characters each.
3. A new member selects **Join crew** and sends the generated request to the administrator. In the administrator profile, select **Add by request**. Check the name, login and code. Confirm with the crew password, return the response and compare crew IDs.
4. Optionally enter your employee ID in Profile. Up to 20 digits are supported, including leading zeros.
5. Set the first working day of your rotation. Check dates on both phones.

## Shared log

Use **+ Job** or dictate a title. The creator is selected by default. Add participants when creating or editing a job. After sync, compare the title, time and participants on the second phone. Pause the shared job there, wait for sync and resume on the first phone. Compare elapsed times.

All members can see the crew log. Updates can travel through other phones. If sync stops, check permissions, Bluetooth, the rotation schedule and Android background restrictions.

## Daily schedule
 
Use **Settings → Workday and briefing** to set local shift hours. Tap the briefing time to enable automatic starts. Choose a working minute outside breaks. Finish the briefing manually. Both phones need version 0.32 to exchange custom schedules.

Tap a segment on the timeline or a row to see details. Overlapping jobs count once. The table shows default hours.

| Local time | Event |
| --- | --- |
| 08:00–18:00 | Shift |
| 10:00–10:30 | Coffee |
| 12:00–13:30 | Lunch |
| 15:00–15:30 | Coffee |
| 17:00–17:30 | Coffee |

The schedule affects elapsed time. Resume manually paused timers yourself. During a coffee break you can confirm work or schedule a start after the break. During work hours, five minutes of inactivity without a selection starts a work planning entry.

On rotation, the administrator syncs around the clock. Members sync during the shift, including breaks, and while working at night. Background sync stops between rotations. Reopen the app after an Android force stop.

## Google Drive

Open **Profile → Google Drive sync**, select a personal account and grant access. Trigada checks for updates roughly every 15 minutes during sync hours. Use **Sync now** for an immediate check. See [Security](../SECURITY.md) for data and key handling.

## Moving from 0.25

Sync all phones in the old app, confirm that the administrator has every job and stop editing the old log. Before creating a new profile, select **Import from 0.25 · root** on the administrator’s phone. Use Magisk or select a local copy of the journal2 file. Check the crew list and job count before saving. Set new passwords.

For imported profiles, select **Connect crew member** on the administrator’s phone and **Find crew** on the member’s phone. Confirm only if the codes match on both screens. Verify one member before connecting everyone else. Members do not need root.

## Main classes

- Gate, Main and Screen handle sign-in and the UI. Language and Lang select the interface language and translate display strings.
- Store keeps signed records. Wire encodes updates. Shared combines changes to shared jobs.
- Rotation, Shift and Timeline calculate schedules, breaks and durations.
- Radio, Join and Transfer handle device pairing and exchange.
- DriveSync, GoogleDisk and CloudData handle Drive access and copy validation.

## Past jobs

Open **＋ Job**, enter a title and select **Add a past job**. Set the start and end dates and times. For an overnight job select the following day as the end date. The full interval counts by default. Select **Deduct coffee and lunch breaks** to exclude scheduled breaks. Check the duration and participants, then tap **Save**.

The entry is saved as finished. Active timers keep running. You can add past jobs manually during time off without starting background sync.
