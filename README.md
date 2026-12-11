# Iron Frog

Personal Android fitness tracker for an 8-week muscle and cardio plan.

- Log lifts with routines you build, swap exercises for the day, rest timer.
- Reads Galaxy Watch data (workouts, heart rate, resting heart rate, sleep, steps, weight) from Samsung Health through Health Connect.
- Sends finished lifting workouts and bodyweight back to Health Connect so Samsung Health can show them.
- Weekly bodyweight, waist and progress photos (photos stay on the phone).

Every push to `main` builds the app with GitHub Actions and puts `IronFrog.apk` on the **Latest** release.

`signing/ironfrog.keystore` is a key made only for this private, sideloaded app, so each new build installs over the last one.
