package com.the_closing_speaker;

import android.graphics.drawable.Animatable;
import androidx.annotation.NonNull;
import android.view.View;

import com.the_closing_speaker.databinding.ItemHeaderBinding;
import com.xwray.groupie.ExpandableGroup;
import com.xwray.groupie.ExpandableItem;

/**
 * Created by jacob on 8/7/17.
 */

public class ExpandableHeaderItem extends HeaderItem implements ExpandableItem {

    private ExpandableGroup expandableGroup;

    private final int index;
    private final int count;

    /** index and count place the row in its segmented list, which sets its corner shape. */
    public ExpandableHeaderItem(String titleStringResId, String subtitleResId, int index, int count) {
        super(titleStringResId, subtitleResId);
        this.index = index;
        this.count = count;
    }

    private void paint(ItemHeaderBinding binding) {
        boolean expanded = expandableGroup.isExpanded();
        binding.headerItem.setBackground(CardColors.background(binding.headerItem, index, count,
                expanded ? CardColors.TOP : CardColors.WHOLE, expanded));
        float density = binding.getRoot().getResources().getDisplayMetrics().density;
        int gap = expanded && index > 0 ? CardColors.OPEN_GAP_DP : CardColors.GAP_DP;
        int top = index == 0 ? 8 : gap;
        int bottom = expanded || index < count - 1 ? 0 : 8;
        View root = binding.getRoot();
        root.setPadding(root.getPaddingStart(), Math.round(top * density),
                root.getPaddingEnd(), Math.round(bottom * density));
        int onColor = CardColors.onFill(binding.headerItem, expanded);
        binding.title.setTextColor(onColor);
        binding.subtitle.setTextColor(onColor);
        binding.icon.setColorFilter(onColor);
        binding.subtitle.setVisibility(expandableGroup.isExpanded() ? View.INVISIBLE : View.VISIBLE);
    }

    @Override public void bind(@NonNull final ItemHeaderBinding viewBinding, int position) {
        super.bind(viewBinding, position);

        // Initial icon state -- not animated.
        viewBinding.icon.setVisibility(View.VISIBLE);
        viewBinding.icon.setImageResource(expandableGroup.isExpanded() ? R.drawable.collapse : R.drawable.expand);
        paint(viewBinding);
        viewBinding.headerItem.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                expandableGroup.onToggleExpanded();
                paint(viewBinding);
                bindIcon(viewBinding);
            }
        });
    }

    private void bindIcon(ItemHeaderBinding viewBinding) {
        viewBinding.icon.setVisibility(View.VISIBLE);
        viewBinding.icon.setImageResource(expandableGroup.isExpanded() ? R.drawable.collapse_animated : R.drawable.expand_animated);
        Animatable drawable = (Animatable) viewBinding.icon.getDrawable();
        drawable.start();
        viewBinding.icon.setColorFilter(CardColors.onFill(viewBinding.headerItem, expandableGroup.isExpanded()));
    }

    @Override public void setExpandableGroup(@NonNull ExpandableGroup onToggleListener) {
        this.expandableGroup = onToggleListener;
    }
}