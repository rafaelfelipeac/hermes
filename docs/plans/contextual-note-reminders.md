# Contextual reminders for notes

Deferred idea for the Knowledge Base. A runner who wrote “I started too fast” after one race could ask Hermes to show that lesson before the next one.

## Possible first version

- Offer an optional “Remind me when…” action on a session note or a general note. Keep the original note and its link to the session.
- Let the user choose workouts, events or both, with an optional category such as running. For example, a reminder for running events would skip cycling events and ordinary runs.
- Show a small indicator on matching Home and Events cards. Tapping it shows the relevant notes and why they matched. Keep completion one tap.
- Allow reminders to be edited or turned off without deleting the note. Existing notes start with reminders off, including those previously marked important.

## Decisions for later

Decide when to surface reminders and how to dismiss one occurrence. Start with local rules. Distance-specific matches such as a half marathon need reliable distance data. Automatic suggestions from past notes can be evaluated separately.

The old `feat/knowledge-base` branch at `abfc425` has examples in `ImportantNoteMatcher` and `ImportantNotesBadgeState`. Use the stored notes as the source and keep private text out of Activity.
