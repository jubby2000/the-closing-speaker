const { initializeApp } = require('firebase-admin/app');
const { getFirestore, FieldValue, Timestamp } = require('firebase-admin/firestore');
const { onDocumentCreated, onDocumentDeleted } = require('firebase-functions/v2/firestore');
const { onSchedule } = require('firebase-functions/v2/scheduler');
const functionsV1 = require('firebase-functions/v1');

initializeApp();
const db = getFirestore();

const LIKE_PATH = 'users/{uid}/likes/{quoteId}';

async function bump(quoteId, delta) {
  await db.doc(`quote_stats/${quoteId}`).set({ likes: FieldValue.increment(delta) }, { merge: true });
}

exports.onLikeCreated = onDocumentCreated(LIKE_PATH, (event) => bump(event.params.quoteId, 1));
exports.onLikeDeleted = onDocumentDeleted(LIKE_PATH, (event) => bump(event.params.quoteId, -1));

// Builds the one document the app downloads: all-time totals and last-7-days counts.
exports.buildStats = onSchedule('every 3 hours', async () => {
  const totals = await db.collection('quote_stats').where('likes', '>', 0).get();
  const likes = {};
  let totalLikes = 0;
  totals.forEach((d) => {
    const n = d.get('likes');
    likes[d.id] = n;
    totalLikes += n;
  });

  const since = Timestamp.fromMillis(Date.now() - 7 * 24 * 60 * 60 * 1000);
  const recent = await db.collectionGroup('likes').where('createdAt', '>=', since).select().get();
  const trending = {};
  recent.forEach((d) => {
    trending[d.id] = (trending[d.id] || 0) + 1;
  });

  await db.doc('stats/current').set({
    updatedAt: FieldValue.serverTimestamp(),
    totalLikes,
    likes,
    trending,
  });
});

// When an account is deleted, remove its data. Deleting each like fires onLikeDeleted.
exports.onUserDeleted = functionsV1.auth.user().onDelete(async (user) => {
  await db.recursiveDelete(db.doc(`users/${user.uid}`));
});
