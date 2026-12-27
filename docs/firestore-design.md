# Firestore design for likes, backup and sync

## Goals
- Back up and restore a user's liked quotes, and sync them across devices.
- Rank quotes, authors, topics and sources by how many people liked them.
- Keep reads cheap. Keep the quotes themselves out of Firestore.

## Rules of the design
1. The quotes ship inside the app (`quotes_clean.db`). Firestore never stores quote text.
2. A quote's `_id` in that file is its permanent ID. Never renumber or reuse an ID. New quotes get new numbers.
3. Likes are one doc per user per quote. The doc ID is the quote ID, so a user can like a quote only once.
4. Clients never write totals. Cloud Functions do.
5. The app reads one stats document, then ranks locally.

## Data model

| Path | Fields | Written by | Read by |
|---|---|---|---|
| `users/{uid}` | `displayName?`, `updatedAt?` | the user | the user |
| `users/{uid}/likes/{quoteId}` | `createdAt` (server time) | the user | the user |
| `quote_stats/{quoteId}` | `likes` (number) | functions | functions |
| `stats/current` | `updatedAt`, `totalLikes`, `likes{id:n}`, `trending{id:n}` | functions | any signed-in user |

`stats/current` holds only quotes with at least one like. With 3,088 quotes it stays far below the 1 MiB document limit.

## Sign-in
Start with anonymous sign-in on first launch, so likes work at once. Later the user can link a Google account to the same UID, which keeps their likes. A new device signs in with Google and gets the same UID.

## Flows
- **Like:** the app writes `users/{uid}/likes/{quoteId}` and saves the like in the local file. Offline writes queue and sync later.
- **Unlike:** delete that doc.
- **New device or restore:** sign in, read `users/{uid}/likes`, mark those quotes as liked locally.
- **Totals:** `onLikeCreated` and `onLikeDeleted` add or subtract 1 on `quote_stats/{quoteId}`.
- **Stats snapshot:** `buildStats` runs every 3 hours. It reads `quote_stats` where `likes > 0` and the last 7 days of likes, then writes `stats/current`.
- **Account deletion:** the app first deletes every doc in `users/{uid}/likes`, then deletes the account. Each deleted like lowers the total. (Cloud Functions has no auth-delete trigger on the 2nd generation, which is the only kind that runs on current Node versions.)
- **App start:** download `stats/current` (one read), put it in a local table `like_totals(quote_id, likes, trending)`.

## Rankings (all local SQL)
The app joins `like_totals` to `quotes`. Author key: group name if set, otherwise first and last name.

```sql
-- Most liked authors
SELECT COALESCE(NULLIF("Author Group Name",''), "Author First Name" || ' ' || "Author Last Name") AS author,
       SUM(t.likes) AS likes
FROM quotes q JOIN like_totals t ON t.quote_id = q._id
GROUP BY author ORDER BY likes DESC;

-- Most liked topics
SELECT Topic, SUM(t.likes) FROM quotes q JOIN like_totals t ON t.quote_id = q._id
GROUP BY Topic ORDER BY 2 DESC;

-- Trending this week
SELECT q._id, t.trending FROM quotes q JOIN like_totals t ON t.quote_id = q._id
WHERE t.trending > 0 ORDER BY t.trending DESC;

-- Most liked within one topic
SELECT q._id, t.likes FROM quotes q JOIN like_totals t ON t.quote_id = q._id
WHERE q.Topic = ? ORDER BY t.likes DESC;
```
Other cuts use the same join: by source (`Reference`), by year (`Date`), and a user's own likes grouped by topic or author.

## Cost and limits
- Needs the Blaze plan (pay as you go) for Cloud Functions. At this size the bill should be close to zero.
- `buildStats` reads at most about 3,100 totals plus the week's likes every 3 hours.
- Triggers are delivered at least once, so a retry can add a like twice. The error is small. If it grows, add a monthly job that recounts from `users/*/likes`.
- Likes are limited by one per user per quote. Anonymous accounts are cheap to make, so turn on App Check (Play Integrity) before launch.
- Deleting the app data signs the anonymous user out and loses its likes. Prompt people to link Google.

## Setup steps
1. Create a new Firebase project. Choose Firestore in **Native mode** (not Datastore mode).
2. Upgrade to Blaze. Set a budget alert.
3. Turn on Authentication: Anonymous and Google.
4. Add the Android app `com.itsjacob.the_closing_speaker` and download `google-services.json` into `app/`. The file is git-ignored, so each developer downloads their own.
5. From `firebase/`: `firebase deploy --only firestore,functions`.
6. Turn on App Check with Play Integrity.

## Not decided
- Copy and share counts. Same shape works: `users/{uid}/copies/{quoteId}` plus a second counter.
- Comments, user-submitted quotes and flagging. They need moderation, so they are out of this version.
