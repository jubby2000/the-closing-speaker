package com.the_closing_speaker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

/** A column of letters on the screen edge. Touch or drag along it to jump through a long list. */
public class AlphabetRail extends View {

    public interface Listener {
        void onLetter(String letter);

        void onRelease();
    }

    private final List<String> letters = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float letterHeight;
    private int active = -1;
    private Listener listener;

    public AlphabetRail(Context context, AttributeSet attrs) {
        super(context, attrs);
        float density = context.getResources().getDisplayMetrics().density;
        letterHeight = 20 * density;
        paint.setTextSize(11 * density);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void setLetters(List<String> newLetters) {
        letters.clear();
        letters.addAll(newLetters);
        requestLayout();
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = (int) (28 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(width, (int) (letters.size() * letterHeight));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int normal = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        int highlight = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary);
        float x = getWidth() / 2f;
        for (int i = 0; i < letters.size(); i++) {
            paint.setColor(i == active ? highlight : normal);
            float y = i * letterHeight + letterHeight / 2f - (paint.ascent() + paint.descent()) / 2f;
            canvas.drawText(letters.get(i), x, y, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                if (letters.isEmpty()) {
                    return true;
                }
                getParent().requestDisallowInterceptTouchEvent(true);
                int index = (int) (event.getY() / letterHeight);
                index = Math.max(0, Math.min(letters.size() - 1, index));
                if (index != active) {
                    active = index;
                    invalidate();
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (listener != null) {
                        listener.onLetter(letters.get(index));
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                active = -1;
                invalidate();
                if (listener != null) {
                    listener.onRelease();
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}
