Open the Firebase console for project `lively-rune-t4flp` and select Firestore database `ai-studio-d5039ba3-7002-4a26-8193-f65a49d3fd05`. Verify both IDs before editing. Leave the default database, authentication settings, indexes, and all data untouched.

In the Rules tab, copy the current complete rules into a private rollback backup. Preserve the entire current rules file. Inside the existing `match /databases/{database}/documents` block, alongside the users match, insert the following single match. If an existing rule already grants access to this path, including through a wildcard, or a slotOneShares match exists with different behavior, stop and report the conflict instead of publishing. If this exact block is already deployed, skip the edit.

```text
    match /slotOneShares/{key} {
      function validShare() {
        let data = request.resource.data;
        return request.auth != null
          && key.matches('[a-f0-9]{32}')
          && data.keys().hasOnly(['ownerId', 'schedule', 'updatedAt'])
          && data.ownerId == request.auth.uid
          && data.schedule is string
          && data.schedule.size() <= 250000
          && data.updatedAt == request.time;
      }

      allow get: if request.auth != null && key.matches('[a-f0-9]{32}');
      allow create: if validShare() && request.resource.data.schedule.size() > 0;
      allow update: if validShare()
        && resource.data.ownerId == request.auth.uid
        && resource.data.schedule.size() > 0;
      allow list, delete: if false;
    }
```

Validate syntax and review the diff. Publish only if this is the sole change to that named database. Check the active version after publication. Use simulations, without writing real documents, to verify that a signed-in user can get a specific 32-character lowercase hex share key, an anonymous user cannot get it, and collection listing is denied. Confirm that ownership cannot change, and a stopped share (empty schedule) cannot be reactivated or deleted. Check that access to other users' private subcollections remains denied. Report the project, database, rules version and checks actually performed. If the console cannot select the exact named database or lacks permission, stop and report the blocker. Do not loosen any other rule or publish an APK.
