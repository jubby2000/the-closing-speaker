package com.the_closing_speaker;

import android.os.Build;
import android.text.Html;
import android.text.Spanned;

/**
 * Turns quote text from the database (HTML with &lt;b&gt;, &lt;i&gt;, &lt;u&gt;, &lt;br&gt; and
 * &lt;blockquote&gt;) into styled text for a TextView.
 */
public final class QuoteText {

    private QuoteText() {}

    public static CharSequence fromHtml(String html) {
        if (html == null) {
            return "";
        }
        Spanned spanned;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            spanned = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT);
        } else {
            spanned = Html.fromHtml(html);
        }
        // Block tags such as <blockquote> leave trailing line breaks. Cut them off.
        int end = spanned.length();
        while (end > 0 && Character.isWhitespace(spanned.charAt(end - 1))) {
            end--;
        }
        return spanned.subSequence(0, end);
    }
}
