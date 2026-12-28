package com.the_closing_speaker;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.widget.Toast;

/** Copies a quote with its author and source, in the same form the app has always used. */
public final class QuoteCopy {

    private QuoteCopy() {}

    /** The quote, then "- Author, Reference" on its own line. */
    public static String format(CharSequence quote, CharSequence author, CharSequence reference) {
        StringBuilder sb = new StringBuilder(quote == null ? "" : quote.toString().trim());
        sb.append("\n- ").append(author == null ? "" : author);
        if (reference != null && reference.length() > 0) {
            sb.append(", ").append(reference);
        }
        return sb.toString();
    }

    public static void copy(Context context, CharSequence quote, CharSequence author, CharSequence reference) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Quote", format(quote, author, reference)));
        // Android 13 and up shows its own "copied" notice, so only older phones need one.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show();
        }
    }
}
