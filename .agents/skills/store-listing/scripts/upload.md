# Play Console quirks

- The listing page's file inputs don't exist until "Open asset library" is clicked. That opens a side
  panel with a search box, the uploaded assets and an upload button.
- The "Open asset library" buttons go in this order: app icon, feature graphic, phone screenshots,
  then the other devices. A full slot greys its button out, but it still counts.
- The panel's input takes `.jpeg,.jpg,.png` and several files at once.
- The browse MCP can only hand over files under `/tmp`.
- An upload attaches to the slot whose panel is open. Several files attach in the order they finish
  uploading, not the order given.
- To set the order, remove them from the slot, then reattach one at a time. In the panel, click the
  row's `[role=checkbox][aria-label="<file name>"]`, then the "Attach to listing" button. The panel
  may close after each attach, so reopen it when the checkbox is gone.
- Close the panel with the X at its top right, about (1419, 84).
- Each attached image has a `Remove <file name>` button. A sticky header covers some of them, so
  click them with `locator.evaluate(el => el.click())`.
- The footer buttons are "Discard", "Save as draft" and "Next".
- "Next" leads to Review, with an AI asset declaration. Pick "Label assets as created or edited
  using AI". The dialog has one `[role=checkbox]` per asset. Tick them all, then press "Label assets
  and submit".
- Then "Save". A dialog offers "Go to overview". There, "Submit N changes for review" and "Send
  changes for review". Check that the listed changes are only the listing's.
- Uploading a file with the same bytes as an existing asset attaches that asset, under its old name,
  instead of adding a new one.
- If a release is still in review, submitting asks "Do you want to restart your review?". Restarting
  delays the release, so cancel and ask the user.
