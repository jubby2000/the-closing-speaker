package com.the_closing_speaker;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import com.google.android.material.snackbar.Snackbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import android.text.SpannableStringBuilder;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import java.util.List;

/**
 * Created by jacob on 4/11/16.
 */
public class FavoritesCardViewAdapter extends RecyclerView.Adapter<CardViewHolder> {

    private final String LOG_TAG = DetailCardViewAdapter.class.getSimpleName();

    List<Quote> quotes;
    Context mContext;
    String mBold;
    String mItalics;
    String mUnderline;
    String mQuotationMark;
//    ExternalDbOpenHelper mDbHelper;
//    SQLiteDatabase db;

    ContentValues values = new ContentValues();

    FavoritesCardViewAdapter(Context context, List<Quote> quotes) {
        this.mContext = context;
        this.quotes = quotes;
    }

    @Override
    public CardViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.card_view, parent, false);
        CardViewHolder cardViewHolder = new CardViewHolder(view);
        mBold = mContext.getResources().getString(R.string.format_text_bold);
        mItalics = mContext.getResources().getString(R.string.format_text_italics);
        mUnderline = mContext.getResources().getString(R.string.format_text_underline);
        mQuotationMark = mContext.getResources().getString(R.string.format_text_quotation_mark);

        return cardViewHolder;
    }

    @Override
    public void onBindViewHolder(final CardViewHolder holder, final int position) {

        String authorConcat = quotes.get(position).firstName + " " + quotes.get(position).lastName;
        String sourceConcat;

        //Check if a date exists, and if it does append it to the reference, if not, don't.
//        if (quotes.get(position).date != null){
//            sourceConcat = quotes.get(position).reference + ", " + quotes.get(position).date;
//        } else {
//            sourceConcat = quotes.get(position).reference;
//        }

        if (quotes.get(holder.getAdapterPosition()).date != null){
            if (quotes.get(holder.getAdapterPosition()).pageNumber != null) {
                sourceConcat = quotes.get(holder.getAdapterPosition()).reference
                        + ", " + quotes.get(holder.getAdapterPosition()).date
                        + ", " + quotes.get(holder.getAdapterPosition()).pageNumber;
            } else {
                sourceConcat = quotes.get(holder.getAdapterPosition()).reference
                        + ", " + quotes.get(holder.getAdapterPosition()).date;
            }
        } else {
            if (quotes.get(holder.getAdapterPosition()).pageNumber != null) {
                sourceConcat = quotes.get(holder.getAdapterPosition()).reference
                        + ", " + quotes.get(holder.getAdapterPosition()).pageNumber;
            } else {
                sourceConcat = quotes.get(holder.getAdapterPosition()).reference;
            }

        }

        //Check if a group author name exists, it it does use it, otherwise, use the concatenated author first and last name.
        if (quotes.get(position).groupName != null) {
            holder.mAuthorView.setText(quotes.get(position).groupName);
        } else {
            holder.mAuthorView.setText(authorConcat);
        }

        // The quote column holds HTML (bold, italics, underline, line breaks).
        CharSequence text = QuoteText.fromHtml(quotes.get(position).quote);
        CardColors.tintQuoteCard(holder.mCardView, holder.mFavorite,
                holder.mAuthorView, holder.mQuoteView, holder.mReferenceView);

        long id = quotes.get(holder.getAdapterPosition()).id;
        boolean isFavorite = quotes.get(holder.getAdapterPosition()).favorite;
        holder.mQuoteView.setText(text);
        holder.mReferenceView.setText(sourceConcat);
        holder.mFavorite.setTag(isFavorite);
        holder.mCardView.setTag(R.id.databaseId, id);
        holder.setTransitionNames(id);
        holder.mCardView.setTag(R.id.adapterPosition, position);

        if (MainActivity.getIsFavorite() != null && MainActivity.getFavoritePosition() != -1) {
            if (holder.getAdapterPosition() == MainActivity.getFavoritePosition()) {
                quotes.get(holder.getAdapterPosition()).favorite = MainActivity.getIsFavorite();
            }
        }

        //Set image as Favorite if already favorited in the database
        if (quotes.get(position).favorite) {
            holder.mFavorite.setImageResource(R.drawable.ic_favorite_black_24dp);
            holder.mFavorite.getDrawable()
                    .mutate()
                    .setColorFilter(ContextCompat.getColor(mContext,
                            R.color.favorite), PorterDuff.Mode.SRC_ATOP);
        } else {
            holder.mFavorite.setImageResource(R.drawable.ic_favorite_border_black_24dp);
            holder.mFavorite.getDrawable()
                    .mutate()
                    .setColorFilter(ContextCompat.getColor(mContext,
                            R.color.gray), PorterDuff.Mode.SRC_ATOP);
        }

        //Switch image on click with a Snackbar to explain what's happening
        holder.mFavorite.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
//
                    holder.mFavorite.setImageResource(R.drawable.ic_favorite_border_black_24dp);
                    holder.mFavorite.getDrawable()
                            .mutate()
                            .setColorFilter(ContextCompat.getColor(v.getContext(),
                                    R.color.gray), PorterDuff.Mode.SRC_ATOP);

                    // Saves the change on this phone and in the cloud, then offers Undo.
                    removeWithUndo(v.getContext(), FavoritesFragment.mRecyclerView,
                            holder.getAdapterPosition(), true);

                if (getItemCount() == 0) {
                    FavoritesFragment.setEmptyView();
                }

//                    notifyDataSetChanged();
//                }
            }
        });
    }

    /**
     * Removes a quote from the Favorites list and shows a Snackbar with Undo, which puts it back
     * everywhere. With saveRemoval the removal is also saved on this phone and in the cloud; pass
     * false when something else already saved it.
     */
    public void removeWithUndo(final Context context, View anchor, final int position,
                               boolean saveRemoval) {
        if (position < 0 || position >= getItemCount()) return;
        final Quote removed = quotes.get(position);
        removed.favorite = false;
        if (saveRemoval) {
            setFavorite(context, removed.id, false);
        }
        removeItem(position);

        Snackbar.make(anchor, R.string.removed_from_favorites_snackbar, Snackbar.LENGTH_LONG)
                .setAction(R.string.undo, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        removed.favorite = true;
                        setFavorite(context, removed.id, true);
                        int at = Math.min(position, quotes.size());
                        quotes.add(at, removed);
                        notifyItemInserted(at);
                        FavoritesFragment.setListView();
                    }
                })
                .show();
    }

    /**
     * For an unlike already saved elsewhere (the quote screen): removes the card with this id if
     * it is still shown, and shows the Undo bar either way. Undo likes the quote again, and the
     * list reloads with it.
     */
    public void removeByIdWithUndo(final Context context, View anchor, final long quoteId) {
        for (int i = 0; i < quotes.size(); i++) {
            if (quotes.get(i).id == quoteId) {
                removeWithUndo(context, anchor, i, false);
                return;
            }
        }
        Snackbar.make(anchor, R.string.removed_from_favorites_snackbar, Snackbar.LENGTH_LONG)
                .setAction(R.string.undo, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        setFavorite(context, quoteId, true);
                    }
                })
                .show();
    }

    private void setFavorite(Context context, long quoteId, boolean favorite) {
        ContentValues update = new ContentValues();
        update.put(ExternalDbContract.QuoteEntry.FAVORITE, favorite ? "true" : "false");
        new UpdateDataTask(context).execute(ExternalDbContract.QuoteEntry.TABLE_NAME, update,
                "_id=" + quoteId, null);
        LikesRepository.get().setLike(context, quoteId, favorite);
    }

    public void addItem(int position) {
        if (position > getItemCount()) return;

        quotes.add(position, new Quote(quotes.get(position).id,
                quotes.get(position).firstName,
                quotes.get(position).lastName,
                quotes.get(position).groupName,
                quotes.get(position).topic,
                quotes.get(position).quote,
                quotes.get(position).reference,
                quotes.get(position).date,
                quotes.get(position).pageNumber,
                quotes.get(position).favorite));
        notifyItemInserted(position);
    }

    public void removeItem(int position) {
        if (position >= getItemCount()) return;

        quotes.remove(position);
        notifyItemRemoved(position);
    }

    @Override
    public int getItemCount() {

        return quotes.size();
    }

    @Override
    public void onAttachedToRecyclerView(RecyclerView recyclerView) {
        super.onAttachedToRecyclerView(recyclerView);
    }

    public static CharSequence setSpanBetweenTokens(CharSequence text, String token)
    {
        int tokenLen = token.length();
        int start = text.toString().indexOf(token) + tokenLen;
        int end = text.toString().indexOf(token, start);


        //Ensure that multiple tokens within text will be formatted, not just one instance or the last.
        while (start > -1 && end > -1)
        {
            SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder(text);

            switch(token){
                case "###":
                    spannableStringBuilder.setSpan(new StyleSpan(Typeface.BOLD), start, end, 0);
                    break;
                case "***":
                    spannableStringBuilder.setSpan(new StyleSpan(Typeface.ITALIC), start, end, 0);
                    break;
                case "___":
                    spannableStringBuilder.setSpan(new UnderlineSpan(), start, end, 0);
            }

            // Delete the tokens before and after the span
            spannableStringBuilder.delete(end, end + tokenLen);
            spannableStringBuilder.delete(start - tokenLen, start);
            text = spannableStringBuilder;

            start = text.toString().indexOf(token, end - tokenLen - tokenLen) + tokenLen;
            end = text.toString().indexOf(token, start);
        }

        return text;
    }

}