# Save terminal output as text

Open the terminal actions menu and choose **Export terminal output**. Review
the retained text in Klyro before choosing where to save it. The review
shows the newest page first, but the file is written in chronological
order. It contains at most 256 Ki UTF-16 code units encoded as UTF-8. If
that limit leaves out older retained text, the review labels the file as
an excerpt. Output already evicted from scrollback is not recoverable.

Saving opens Android's document picker. Klyro writes only to the location
you choose, without requesting additional storage permissions. Selecting
a cloud provider in the Android picker may save the file there; the app
does not send the transcript to any recipient. Check for private values
before choosing a destination.

Closing the picker without a file keeps the review open. The reviewed
text is not written to saved Activity state or a temporary file. If
Android recreates the screen before the picker returns, start the export
again. A provider failure may leave an incomplete destination file.

The Select dialog still has one Copy action. Saving to a file is separate
and does not touch the clipboard.

Device acceptance: save a short sample containing accented text and
emoji; verify the file in Android Files. Repeat with a long transcript
and confirm that the excerpt warning matches the data. Cancel the picker
and confirm Klyro returns to the review without writing anything.
