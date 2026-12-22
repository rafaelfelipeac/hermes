# Activity screenshot import

## What the prototype proved

Hermes Dev accepts an image from the Android share sheet. Bundled ML Kit OCR reads the image on the device and Kotlin rules fill an editable preview with sport, date, distance and moving time. The emulator parsed the supplied Strava run and virtual ride, and a separate Strava run worked on the user's phone. The prototype ends at preview confirmation.

The Android sharing entry point accepts images from any sender. The current extraction rules are verified against Strava's layout and labels. A Garmin Connect screenshot is the next useful sample for testing a second layout. Dates such as `Today` stay blank until the user chooses the activity date.

## From preview to a completed workout

1. Read the screenshot and open the editable preview. Use the activity date the user confirms to find its display week, honoring the configured first day of the week. This also covers screenshots imported after their original week.
2. Look for open workouts or eligible race events of the same sport within that week. Prefer the same date. If a planned distance is available, use how close it is to order plausible matches. A shorter recorded distance can still belong to the planned session.
3. Show the best candidate with its name, date, and planned and recorded values where available. If several candidates are plausible, show a short list. If there is no plausible match, keep the selection empty and let the user choose an eligible item from the week or cancel.
4. Apply the result and completion together only when the user explicitly confirms the selected target. The current quick check remains available for sessions completed without a result. The production change needs a result model, backup compatibility and Activity history before writing data.

## Related ideas for prioritization

- **WhatsApp plan import.** Bring in one week of text from the coach, preview the resulting workouts, and confirm. A later pass can identify updates to sessions already imported.
- **Session notes.** Capture how a workout or race went separately from the plan description. Use `feat/knowledge-base` at `abfc425` as a reference for the link between a note and a session.
- **Weekly share for the coach.** Generate readable text from the selected week. Start with the plan and completion status, and let the athlete include selected results and notes as they become available.
- **Race mode.** Give the event a checklist and a target-pace card. Add result and retrospective once the basic event workflow makes sense.
- **Recall for the next race.** Surface relevant notes and checklist items from similar past races or linked training. Begin with local lookup and the original notes. An optional on-device summary can follow if there is enough history to justify it.
