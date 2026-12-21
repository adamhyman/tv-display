# Display TV

A full-screen synagogue display for Google TV / Android TV (built for the Google TV Streamer 4K).

![The display cycling between the main screen and the memorial board](display-tv.gif)

<img width="863" height="895" alt="ddd (1)" src="https://github.com/user-attachments/assets/034c7b9d-9810-464a-857f-a5eb249c3ee6" />

It shows:

- **Clock, English and Hebrew dates, parasha** and special days (Rosh Chodesh, Yom Tov, Sefirat HaOmer)
- **Zmanim**, calculated on the TV for the shul's location (it works offline)
- **Davening times** from a Google Sheet
- **Upcoming yahrtzeits**, a rolling list calculated from the memorial list
- **Memorial board**: every name, a page at a time, alternating with the main screen. Names with a yahrtzeit in the coming week are highlighted.
- **Switches the TV on and off** at set times each day of the week

The gabbai keeps everything up to date in a Google Sheet. The TV checks the sheet every hour and keeps the last copy, so it keeps working if the internet drops. To pick up a change right away, press **OK** (the center button) on the remote.

---

## 1. Set up the Google Sheet

1. Create one new, blank Google Sheet. All three tabs go in this sheet.
2. Choose *File → Import → Upload* and upload `Settings.csv` from [`sheet-template/`](sheet-template/). For *Import location*, choose **Insert new sheet(s)**. This creates a tab named `Settings`.
3. Do the same for `Davening.csv` and `Memorial.csv`, then delete the empty `Sheet1` tab.
   You should now have three tabs, named exactly **`Settings`**, **`Davening`** and **`Memorial`**. Don't rename them; the app finds its data by these names.
4. On each tab, select all cells (⌘A) and choose *Format → Number → Plain text*. This stops Google from "helpfully" turning times and numbers into something else.
5. Click **Share → General access → Anyone with the link → Viewer**.
6. Copy the sheet ID from the URL. It's the long part between `/d/` and `/edit`:
   `https://docs.google.com/spreadsheets/d/`**`1AbC...xyz`**`/edit`
7. Paste it into [`gradle.properties`](gradle.properties): `displaytv.sheetId=1AbC...xyz`

Until a sheet ID is set, the app shows the demo data from `sheet-template/`.

### The tabs

| Tab | Columns | Notes |
|---|---|---|
| **Settings** | Setting, Value, Notes | Shul name, location (latitude/longitude/time zone), candle lighting minutes, screen timings, TV on/off times, and the message along the bottom. |
| **Davening** | Section, Tefillah, Time | Times are shown exactly as typed. Rows are grouped by Section (e.g. *Weekdays*, *Shabbat*) in sheet order. |
| **Memorial** | English Name, Hebrew Name, Hebrew Day, Hebrew Month, Year of Passing | The Hebrew day is a number (1–30). The month is spelled in English (*Tishrei, Cheshvan, Kislev, Teves, Shevat, Adar, Adar I, Adar II, Nissan, Iyar, Sivan, Tammuz, Av, Elul*) or Hebrew. The board shows names in sheet order. |

**Changing icons and words:** in the Davening tab and the Settings text (Message, ShulName, LocationName), write choices in braces separated by `|`, e.g. `{🥞|🐟|🍳} Breakfast`. The TV shows one of them and switches to another each time the main screen comes back, going through all of them without showing the same one twice in a row. A choice can be empty: `{🎉|} Kiddush` shows the icon only some of the time.

**TV on/off times:** `TvOnSunday`, `TvOffSunday`, … `TvOnSaturday`, `TvOffSaturday`, in the shul's time zone. Write times like `6:00 AM`, `10:30 PM` or `18:30`. For more than one on or off in a day, put them in one cell separated by commas (`6:00 AM, 1:30 PM`) or add another row with the same name. Each one is a single switch at that moment, like a Shabbat clock, and it also runs on Shabbat and Yom Tov. A blank leaves the TV as it is that day, and the TV can still be turned on or off with the remote in between. The TV picks up changes within an hour, or right away when OK is pressed on the remote. This needs step 6 of the install below.

**Yahrtzeit rules used:**
- Passed away in **Adar** of a regular year → in a leap year, observed in Adar I or Adar II according to the `AdarYahrtzeitInLeapYear` setting. Ask your Rav.
- Passed away in **Adar I / Adar II** → observed in Adar in a regular year.
- **30 Cheshvan / 30 Kislev** in a year where that month has only 29 days → observed on the 1st of the next month.
- **30 Adar I** in a regular year → observed on 30 Shevat.

**Zmanim shown:** Alot (72 min), Misheyakir (10.2°), Netz, Sof Zman Shema (MGA and GRA), Sof Zman Tefilah (GRA), Chatzot, Mincha Gedolah, Plag, Candle Lighting (Erev Shabbat/Yom Tov), Shekiah and Tzeit (8.5°). Start times are rounded up to the next minute and deadlines are rounded down. Please have your Rav confirm the opinions. They're easy to change in [`DayInfo.kt`](app/src/main/java/tv/zman/display/jewish/DayInfo.kt).

---

## 2. Install the tools (one time, on your Mac)

1. Install **Android Studio**: https://developer.android.com/studio (or `brew install --cask android-studio`).
2. Open it, choose **Open**, and select this `tv-display` folder. Let it finish "Gradle sync" (the progress bar along the bottom).

The Android SDK is already installed at `~/Library/Android/sdk`, so Android Studio should find it.

## 3. Try it on the Google TV emulator

In Android Studio, pick the **GoogleTV** device in the toolbar dropdown and press the green ▶ Run button.

From the terminal instead:

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
~/Library/Android/sdk/emulator/emulator -avd GoogleTV &
./gradlew installDebug
~/Library/Android/sdk/platform-tools/adb shell am start -n tv.zman.display/.MainActivity
```

## 4. Install it on the Google TV Streamer

1. **Turn on developer mode:** on the TV go to *Settings → System → About*, scroll to **Android TV OS build** and click it 7 times.
2. **Turn on wireless debugging:** *Settings → System → Developer options → Wireless debugging → On*. Then choose **Pair device with pairing code**. Keep that screen open.
3. Your Mac and the TV must be on the same Wi-Fi network. On the Mac, run:
   ```sh
   adb=~/Library/Android/sdk/platform-tools/adb
   $adb pair <IP:PAIRING-PORT shown on TV>      # then enter the 6-digit code
   $adb connect <IP:PORT shown on the Wireless debugging screen>
   ```
4. Install and launch:
   ```sh
   ./gradlew installDebug
   $adb shell am start -n tv.zman.display/.MainActivity
   ```
   After that, **Display TV** appears in the TV's Apps row and can be opened with the remote.
5. **Make it start automatically** when the TV turns on (only needed once per TV):
   ```sh
   $adb shell appops set tv.zman.display SYSTEM_ALERT_WINDOW allow
   $adb shell appops write-settings
   ```
   This grants "display over other apps", which Android requires before an app may open itself at startup. Google TV has no on-screen setting for it. The second command saves it right away; otherwise it can be lost if the TV restarts in the next half hour.

6. **Let it switch the TV on and off** on the schedule in the Settings tab (only needed once per TV):
   ```sh
   $adb shell dpm set-active-admin tv.zman.display/.power.TvAdmin
   ```
   This makes the app a "device admin" so it can put the Streamer to sleep at the off time; the only power it asks for is locking the screen. The Streamer then tells the TV to switch off, and to switch on when it wakes, over HDMI-CEC. Check that the TV's own HDMI-CEC setting is on (Samsung calls it *Anynet+*, LG *SimpLink*, Sony *Bravia Sync*, Roku *Control other devices*).

   **Roku TVs** (Hisense, TCL, …) switch on over HDMI-CEC but ignore its "standby", and just show *looking for signal*. The app switches them off (and on) over the Wi-Fi instead, the way the Roku phone app does. It finds the TV by itself; to pick a specific TV, put its IP address in a `RokuTvAddress` setting. On the TV:
   - *Settings → System → Advanced system settings → Control by mobile apps → Network access*: **Default** (otherwise the TV refuses).
   - *Settings → System → Power → Fast TV start*: **On**, so the TV still listens while it's off.
   A device admin can't be uninstalled until it's removed: `$adb shell dpm remove-active-admin tv.zman.display/.power.TvAdmin`.

To update the app later (not the data, which comes from the sheet), repeat steps 3–4.
