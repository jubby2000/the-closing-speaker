package com.the_closing_speaker;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;

import androidx.annotation.NonNull;

import com.google.android.material.chip.Chip;
import com.the_closing_speaker.databinding.ItemChipsBinding;
import com.xwray.groupie.databinding.BindableItem;

import java.util.List;

/** The open part of a letter card: one chip per topic or author. */
public class ChipsItem extends BindableItem<ItemChipsBinding> {

    private final List<String> names;
    private final int colorIndex;

    public ChipsItem(List<String> names, int colorIndex) {
        this.names = names;
        this.colorIndex = colorIndex;
    }

    @Override
    public int getLayout() {
        return R.layout.item_chips;
    }

    @Override
    public void bind(@NonNull ItemChipsBinding binding, int position) {
        binding.chipsCard.setBackground(CardColors.background(binding.chipsCard, colorIndex, CardColors.BOTTOM));
        int onColor = CardColors.onContainer(binding.chipsCard, colorIndex);
        ColorStateList chipBackground = ColorStateList.valueOf(
                Color.argb(40, Color.red(onColor), Color.green(onColor), Color.blue(onColor)));

        binding.chipGroup.removeAllViews();
        Context context = binding.getRoot().getContext();
        for (final String name : names) {
            Chip chip = new Chip(context);
            chip.setText(name);
            chip.setTextColor(onColor);
            chip.setChipBackgroundColor(chipBackground);
            chip.setChipStrokeWidth(0);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent intent = new Intent(view.getContext(), DetailActivity.class);
                    intent.putExtra("Topic", name);
                    view.getContext().startActivity(intent);
                }
            });
            binding.chipGroup.addView(chip);
        }
    }

    @Override
    public boolean isClickable() {
        return false;
    }
}
