package com.plasticbuild.pb40print;

import android.app.Activity;
import dev.plasticbuild.label.DockActivity;
import dev.plasticbuild.label.Appearance;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

final class Ui {
    static Appearance colors(View view) {
        return ((DockActivity)view.getContext()).appearance;
    }

    static LinearLayout screen(Activity activity, boolean scroll) {
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(colors(panel).bg);
        int side = dp(panel, 20);
        panel.setPadding(side, side, side, side);
        if (scroll) {
            ScrollView view = new ScrollView(activity);
            view.setFillViewport(true);
            view.addView(panel);
            activity.setContentView(view);
        } else {
            activity.setContentView(panel);
        }
        return panel;
    }

    static TextView text(LinearLayout panel, String value, int size, boolean heading) {
        TextView view = new TextView(panel.getContext());
        view.setTextColor(heading ? colors(panel).ink : colors(panel).muted);
        view.setTextSize(size);
        view.setText(value);
        if (heading) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        panel.addView(view);
        return view;
    }

    static void space(LinearLayout panel, int height) {
        panel.addView(new View(panel.getContext()), new LinearLayout.LayoutParams(1, dp(panel, height)));
    }

    static TextView button(LinearLayout panel, String label, boolean primary, Runnable action) {
        android.widget.Button view = new android.widget.Button(panel.getContext(), null,
                android.R.attr.borderlessButtonStyle);
        view.setText(label);
        view.setAllCaps(false);
        view.setTextSize(15);
        view.setGravity(Gravity.CENTER);
        view.setTextColor(primary ? colors(panel).bg : colors(panel).accent);
        int padding = dp(view, 12);
        view.setPadding(padding, 0, padding, 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? colors(panel).accent : colors(panel).tint);
        bg.setCornerRadius(dp(view, 12));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26000000 | (colors(panel).accent & 0xffffff)), bg, null));
        view.setMinHeight(dp(view, 48));
        view.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams layout = panel.getOrientation() == LinearLayout.HORIZONTAL
                ? new LinearLayout.LayoutParams(0, -2, 1)
                : new LinearLayout.LayoutParams(-1, -2);
        layout.setMargins(dp(view, 2), dp(view, 4), dp(view, 2), dp(view, 4));
        panel.addView(view, layout);
        return view;
    }

    static Spinner choices(LinearLayout panel, String[] values, int selection, String label) {
        Spinner view = new Spinner(panel.getContext());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(panel.getContext(),
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        view.setAdapter(adapter);
        view.setSelection(selection);
        view.setContentDescription(label);
        view.setMinimumHeight(dp(view, 48));
        panel.addView(view, new LinearLayout.LayoutParams(-1, dp(view, 52)));
        return view;
    }

    static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    private Ui() {}
}
