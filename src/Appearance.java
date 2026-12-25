package dev.plasticbuild.label;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.util.Locale;

/** Preserve the editor's original preference file when upgrading from 0.1.0. */
public final class Appearance {
    private static final String[] NAMES = {"System", "Dark", "Light", "AMOLED black"};
    private final SharedPreferences prefs;
    private final int mode, customColor;
    public final boolean dark;
    public final int bg, surface, tile, ink, muted, accent, tint, outline;

    public static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(Label.class.getName(), Context.MODE_PRIVATE);
    }

    private static boolean isDark(Context context, int mode) {
        int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == 1 || mode == 3 || (mode == 0 && night == Configuration.UI_MODE_NIGHT_YES);
    }

    public Appearance(Context context) {
        prefs = preferences(context);
        mode = prefs.getInt("theme", 0);
        dark = isDark(context, mode);
        customColor = prefs.getInt("accent", 0);
        accent = customColor == 0 ? (dark ? 0xff67e0bd : 0xff006854) : readable(customColor);
        if (mode == 3) {
            bg = surface = Color.BLACK;
            tile = 0xff161616;
            ink = Color.WHITE;
            muted = 0xffbbbbbb;
        } else if (customColor != 0) {
            bg = mix(dark ? 0xff111111 : 0xfffafafa, accent, .04f);
            surface = dark ? mix(0xff1a1a1a, accent, .035f) : Color.WHITE;
            tile = mix(dark ? 0xff282828 : 0xfff5f5f5, accent, .05f);
            ink = dark ? 0xfffafafa : 0xff202020;
            muted = dark ? 0xffbbbbbb : 0xff595959;
        } else {
            bg = dark ? 0xff101716 : 0xffeff4f2;
            surface = dark ? 0xff1b2524 : Color.WHITE;
            tile = dark ? 0xff293534 : 0xffeff4f2;
            ink = dark ? 0xfff0f8f6 : 0xff152d28;
            muted = dark ? 0xffa7bcb7 : 0xff526b65;
        }
        tint = customColor != 0 || mode == 3 ? mix(surface, accent, dark ? .14f : .10f)
                : dark ? 0xff193f36 : 0xffd2f2e7;
        outline = mix(surface, ink, dark ? .21f : .13f);
    }

    public String name() { return NAMES[mode]; }

    public boolean matches(Context context) {
        return mode == prefs.getInt("theme", 0) && dark == isDark(context,mode)
                && customColor == prefs.getInt("accent", 0);
    }

    void selectTheme(Activity owner, boolean dialog) {
        if (dialog) {
            owner.setTheme(dark ? com.plasticbuild.pb40print.R.style.OptionsDarkTheme
                    : com.plasticbuild.pb40print.R.style.OptionsTheme);
        } else {
            owner.setTheme(dark ? android.R.style.Theme_Material_NoActionBar
                    : android.R.style.Theme_Material_Light_NoActionBar);
        }
    }

    void applyWindow(Activity owner, boolean dialog) {
        if (dialog) return;
        Window w = owner.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(bg));
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(surface);
        w.setNavigationBarContrastEnforced(false);
        w.getDecorView().setSystemUiVisibility(dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    public static int mix(int a, int b, float t) {
        return Color.rgb(Math.round(Color.red(a)*(1-t)+Color.red(b)*t),
                Math.round(Color.green(a)*(1-t)+Color.green(b)*t),
                Math.round(Color.blue(a)*(1-t)+Color.blue(b)*t));
    }

    private int readable(int c) {
        for (int i=0; i<24 && (dark ? Color.luminance(c)<.41 : Color.luminance(c)>.135); i++)
            c=mix(c, dark ? Color.WHITE : Color.BLACK, .08f);
        return c;
    }

    public void choose(Activity owner) {
        new AlertDialog.Builder(owner).setTitle("Appearance")
                .setSingleChoiceItems(NAMES, mode, (dlg, choice) -> {
                    dlg.dismiss();
                    if (mode != choice) {
                        prefs.edit().putInt("theme", choice).apply();
                        owner.recreate();
                    }
                }).setNegativeButton("Cancel",null).show();
    }

    private static int dp(Context c, int n) {
        return Math.round(c.getResources().getDisplayMetrics().density*n);
    }

    private static GradientDrawable swatch(int color, Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context,12));
        return drawable;
    }

    public void palette(Activity owner) {
        LinearLayout pane = new LinearLayout(owner);
        pane.setOrientation(LinearLayout.VERTICAL);
        int pad=dp(owner,18);
        pane.setPadding(pad,0,pad,0);
        TextView sample = new TextView(owner);
        sample.setText("Accent preview");
        sample.setTextColor(bg);
        sample.setGravity(Gravity.CENTER);
        pane.addView(sample,-1,dp(owner,48));
        EditText custom=new EditText(owner);
        custom.setSingleLine(true);
        custom.setHint("#RRGGBB");
        custom.setTextColor(ink);
        custom.setHintTextColor(muted);
        String[] labels={"Green","Orange","Blue","Red","Purple","Pink","Gold","Teal","Indigo"};
        String[] colors={"18C598","FF831A","398BFF","F43840","AC59EF","F84B9A","F9C322","00B7CA","6871FF"};
        for(int n=0; n<labels.length; n+=3) {
            LinearLayout row = new LinearLayout(owner);
            pane.addView(row,-1,-2);
            for(int i=n; i<n+3; i++) {
                String hex="#"+colors[i];
                Button b=new Button(owner);
                b.setText(labels[i]);
                b.setAllCaps(false);
                b.setTextSize(13);
                b.setMinWidth(0);
                b.setPadding(0,0,0,0);
                b.setBackground(swatch(readable(Color.parseColor(hex)),owner));
                b.setTextColor(bg);
                b.setOnClickListener(v -> custom.setText(hex));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(owner,48),1);
                int m=dp(owner,3);
                p.setMargins(m,m,m,m);
                row.addView(b,p);
            }
        }
        TextView hint=new TextView(owner);
        hint.setText("Custom hex color · brightness adjusts for contrast");
        hint.setTextColor(muted);
        pane.addView(hint);
        pane.addView(custom);
        custom.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) {
                String hex=s.toString().trim();
                if (hex.matches("#?[a-fA-F0-9]{6}"))
                    sample.setBackground(swatch(readable(Color.parseColor("#"+hex.replace("#",""))),owner));
            }
        });
        custom.setText(String.format(Locale.ROOT,"#%06X",prefs.getInt("accent",0xff18c598)&0xffffff));
        ScrollView scroll=new ScrollView(owner);
        scroll.setBackgroundColor(surface);
        scroll.addView(pane);
        AlertDialog dialog=new AlertDialog.Builder(owner).setTitle("Accent color").setView(scroll)
                .setNegativeButton("Cancel",null).setNeutralButton("Default",(d,i)->{
                    prefs.edit().remove("accent").apply();
                    owner.recreate();
                }).setPositiveButton("Apply",null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String hex=custom.getText().toString().trim();
            if (!hex.matches("#?[a-fA-F0-9]{6}")) {
                custom.setError("Enter six hex digits");
                return;
            }
            prefs.edit().putInt("accent",Color.parseColor("#"+hex.replace("#",""))).apply();
            dialog.dismiss();
            owner.recreate();
        });
    }
}
