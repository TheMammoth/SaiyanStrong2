# Switching on "Delete account and cloud data"

For Orest, at home. About the Supabase project of ZUDON. Until step 5 is done, nobody sees the button in the app.

Never test this with your own account: it really deletes the cloud backup.

## 1. Look at the database (changes nothing)

Supabase → SQL Editor → New query. Paste all of this, Run:

```sql
-- A: every link to a user or a profile, and what happens to it when the user is deleted
select
  con.conrelid::regclass  as table_name,
  con.conname             as link,
  con.confrelid::regclass as points_to,
  case con.confdeltype
    when 'c' then 'deleted too (good)'
    when 'n' then 'only the id is emptied'
    else 'BLOCKS the deletion'
  end as when_deleted
from pg_constraint con
where con.contype = 'f'
  and con.confrelid in ('auth.users'::regclass, 'public.profiles'::regclass)
  and con.connamespace <> 'auth'::regnamespace
order by 1;
```

Run this one as well:

```sql
-- B: columns in our tables that could hold a user id, to compare with the list of A
select table_name, column_name
from information_schema.columns
where table_schema = 'public' and data_type = 'uuid'
order by 1, 2;
```

And this one:

```sql
-- C: where users have files (no names, only how many)
select bucket_id, count(*) as files, count(distinct owner_id) as owners
from storage.objects
group by 1;
```

What must be in A:

| table_name | points_to | when_deleted |
|---|---|---|
| profiles | auth.users | deleted too (good) |
| coach_invite_codes | profiles | deleted too (good) |
| coach_athletes (2 lines) | profiles | deleted too (good) |
| coach_pushed_templates (2 lines) | profiles | deleted too (good) |
| entitlement_reconcile_flags | profiles | only the id is emptied (fine: the function deletes these lines itself) |

`vbt_summary_usage` is only there when migration 0005 was run. The old tables `athletes`, `custom_exercises`, `gym_sessions`, `training_plans` and
`workout_sessions` are not from ZUDON and were empty.

**Stop and send the result to Claude** when: the line `profiles → auth.users` is missing or says something else, any line says "BLOCKS the deletion",
B shows a table with a user id that isn't in A, or C shows another bucket than `backups`. Then a small migration (0006) is needed first.

## 2. Put the function online

In the browser: Supabase → Edge Functions → Deploy a new function → Via Editor.

1. Name: `delete-account`
2. Delete the example, paste all of `supabase/functions/delete-account/index.ts`.
3. Deploy.
4. Open the function → Details: **"Verify JWT" must be on.**

No secret is needed: Supabase gives the function its keys by itself.

## 3. A test version of the app

Tell Claude: "delete-account is online, build a test version with the button". It sets `ACCOUNT_DELETION_READY` to `true` on the PC only, without a release.

## 4. Test with a second Google account

1. In your normal account first: "Back up now".
2. Sign out, sign in with a **second Google account**. Check the address in Settings twice.
3. "Back up now". In Supabase → Storage → `backups` there is a new folder.
4. Settings → "Delete account and cloud data" → "Delete account".
5. The app says "Your account and cloud data are deleted." and you are signed out. Workouts and videos are still there.
6. In Supabase: the folder is gone, and the second address is gone from Authentication → Users and from the table `profiles`.
7. Also try: with airplane mode on, it must say "This didn't work. Nothing on this phone was changed. Try again." and you stay signed in.
8. Sign in with your normal account and tap "Back up now".

If something goes wrong: Edge Functions → `delete-account` → Logs says at which step it stopped. Send that line to Claude.

## 5. Switch it on for everybody

Tell Claude: "the test was fine". It then:

- sets `ACCOUNT_DELETION_READY` in `presentation/screens/settings/DeleteAccount.kt` to `true`,
- puts the button into `PRIVACY_POLICY.md`, `docs/privacy.html` and `docs/delete-account.html` (today they only name the request),
- updates `docs/privacy_audit.md` and makes a release.

## Good to know

- A coach with a running subscription can't delete the account (the app says why). After cancelling, Paddle keeps the subscription running until the
  paid time is over, so deleting works from that day on.
- A payment that is overdue also counts as running.
- A second phone that is still signed in with the deleted account can stay signed in for up to an hour. If it makes a backup in that time, a file is
  left behind in `backups`. Query C shows it; delete it by hand in Storage.
