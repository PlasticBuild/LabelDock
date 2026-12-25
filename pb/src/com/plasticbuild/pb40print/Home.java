package com.plasticbuild.pb40print;

import dev.plasticbuild.label.DockActivity;
import dev.plasticbuild.label.Appearance;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import dev.plasticbuild.label.Label;
import dev.plasticbuild.label.Updates;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** The launcher also receives PDF Open with and Share requests. */
public final class Home extends DockActivity {
    private static final int PICK_PDF = 71;
    private static final int REVIEW = 72;
    private Updates updates;
    private boolean resumed, reviewing;
    private int stock;
    private TextView paper;
    private TextView pdf;
    private TextView settings;
    private File current;
    private final Runnable queueChanged = this::updateQueue;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        updates = new Updates(this);
        stock = getPreferences(0).getInt("stock", 0);
        if (state != null && state.getString("current") != null) current = new File(state.getString("current"));
        LinearLayout panel = Ui.screen(this, true);
        Ui.space(panel, 6);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(header, -1, -2);
        TextView brand = Ui.text(header, "LabelDock", 34, true);
        brand.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView gear = Ui.button(header, "⚙︎", false, this::showSettings);
        gear.setContentDescription("Settings");
        gear.setTextSize(24);
        gear.setPadding(0,0,0,0);
        gear.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(gear,48),Ui.dp(gear,48)));
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(-.035f);
        Ui.text(panel, "Choose a printer to get started.", 16, false);
        Ui.space(panel, 22);
        LinearLayout small = card(panel, false);
        Ui.button(small, "Design a D30 label", true, () -> edit(-1));
        Ui.space(panel, 16);
        LinearLayout shipping = card(panel, true);
        paper = Ui.button(shipping, paperTitle(), false, () -> paperDialog(null));
        Ui.button(shipping, "Design a PB40 label", true, () -> edit(stock));
        pdf = Ui.button(shipping, "Open shipping PDF", true, () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/pdf");
            startActivityForResult(pick, PICK_PDF);
        });
        Ui.space(shipping, 5);
        Ui.text(shipping, "Review cropping and rotation before printing.", 14, false);
        Ui.space(panel, 14);
        settings = Ui.button(panel, "PB40 print service", false,
                () -> startActivity(new Intent(this, SetupActivity.class)));
        Ui.space(panel, 4);
        Ui.text(panel, "Enable the service to print to the PB40 from other Android apps.", 14, false);
        if (state == null) {
            Intent launch = getIntent();
            if (Intent.ACTION_VIEW.equals(launch.getAction())) paperDialog(launch.getData());
            if (Intent.ACTION_SEND.equals(launch.getAction())) {
                Object extra = launch.getParcelableExtra(Intent.EXTRA_STREAM);
                Uri shared = extra instanceof Uri ? (Uri)extra : null;
                if (shared == null && launch.getClipData() != null && launch.getClipData().getItemCount() > 0)
                    shared = launch.getClipData().getItemAt(0).getUri();
                if (shared != null) paperDialog(shared);
            }
        }
        File[] old = directory().listFiles();
        if (old != null) for (File f : old)
            if (!f.equals(current) && System.currentTimeMillis() - f.lastModified() > 86400000L) f.delete();
    }

    private void showSettings() {
        new AlertDialog.Builder(this).setTitle("LabelDock 0.2.2")
                .setItems(new String[] {
                    "Appearance   ·   " + appearance.name(),
                    "Accent color",
                    "Check for updates",
                    "Daily GitHub checks   ·   " + (updates.automatic() ? "On" : "Off"),
                    "About and privacy"
                }, (dialog, choice) -> {
                    switch (choice) {
                        case 0: appearance.choose(this); break;
                        case 1: appearance.palette(this); break;
                        case 2: updates.check(); break;
                        case 3:
                            updates.setAutomatic(!updates.automatic());
                            Toast.makeText(this, updates.automatic() ? "Daily checks on" : "Daily checks off",
                                    Toast.LENGTH_SHORT).show();
                            break;
                        case 4:
                            new AlertDialog.Builder(this).setTitle("About LabelDock")
                                    .setMessage("Your labels and printer details stay on this phone. Dictation uses your phone’s speech service.\n\n"
                                        + "Update checks contact GitHub for stable releases from PlasticBuild/LabelDock. Downloads require your approval. Android confirms installation.\n\n"
                                        + "Barcode support uses ZXing under Apache 2.0.")
                                    .setPositiveButton("OK", null).show();
                    }
                }).show();
    }

    private String paperTitle() {
        return "Paper    " + Stock.NAMES[stock] + "    ▾";
    }

    private void paperDialog(Uri incoming) {
        if (incoming != null) reviewing = true;
        new AlertDialog.Builder(this).setTitle(incoming == null ? "PB40 paper size" : "Open PDF on PB40")
                .setSingleChoiceItems(Stock.NAMES, stock, null)
                .setPositiveButton(incoming == null ? "Apply" : "Review PDF", (d, i) -> {
                    stock = ((AlertDialog)d).getListView().getCheckedItemPosition();
                    getPreferences(0).edit().putInt("stock", stock).apply();
                    paper.setText(paperTitle());
                    if (incoming != null) openPdf(incoming);
                }).setNegativeButton("Cancel", null)
                .setOnDismissListener(d -> {
                    if (incoming != null && pdf.isEnabled()) resumeChecks();
                }).show();
    }

    private void edit(int size) {
        startActivity(new Intent(this, Label.class).putExtra("stock", size));
    }

    private LinearLayout card(LinearLayout parent, boolean shipping) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int padding = Ui.dp(card, 16);
        card.setPadding(padding, padding, padding, padding);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Ui.dp(card, 22));
        bg.setColor(appearance.surface);
        bg.setStroke(Ui.dp(card, 1), appearance.outline);
        card.setBackground(bg);
        parent.addView(card, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(heading);
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        heading.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        TextView type = Ui.text(names, shipping ? "SHIPPING" : "SMALL LABELS", 12, true);
        type.setLetterSpacing(.12f);
        type.setTextColor(appearance.accent);
        Ui.space(names, 3);
        Ui.text(names, shipping ? "PeriPage PB40" : "Phomemo D30", 22, true);
        heading.addView(new PrinterArt(shipping), Ui.dp(card, 82), Ui.dp(card, 68));
        Ui.space(card, 10);
        return card;
    }

    private final class PrinterArt extends View {
        final boolean shipping;
        final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);

        PrinterArt(boolean shipping) {
            super(Home.this);
            this.shipping = shipping;
        }

        void block(Canvas canvas, int color, float l, float t, float r, float b, float radius) {
            ink.setColor(color);
            canvas.drawRoundRect(l, t, r, b, radius, radius, ink);
        }

        @Override protected void onDraw(Canvas c) {
            c.scale(getWidth() / 82f, getHeight() / 68f);
            int dark = Appearance.mix(Color.BLACK,appearance.accent,appearance.dark ? .39f : .72f);
            int mint = Appearance.mix(Color.WHITE,appearance.accent,appearance.dark ? .66f : .37f);
            if (shipping) {
                block(c, appearance.outline, 6, 48, 77, 55, 4);
                block(c, dark, 6, 14, 77, 51, 9);
                block(c, Appearance.mix(dark,mint,.33f), 6, 8, 77, 32, 9);
                block(c, mint, 33, 16, 50, 20, 2);
                block(c, Appearance.mix(Color.BLACK,dark,.6f), 15, 36, 68, 42, 3);
                block(c, Appearance.mix(Color.WHITE,mint,.58f), 21, 39, 62, 65, 1);
                block(c, dark, 25, 43, 42, 45, 1);
                block(c, dark, 25, 47, 37, 49, 1);
                block(c, dark, 50, 43, 57, 49, 1);
                for (int i = 25; i < 57; i += 4) block(c, dark, i, 53, i + (i % 3 + 1), 61, 0);
            } else {
                c.rotate(-12, 41, 34);
                block(c, dark, 17, 5, 59, 64, 12);
                block(c, mint, 13, 3, 55, 61, 12);
                block(c, dark, 26, 12, 42, 16, 2);
                block(c, dark, 44, 21, 49, 48, 2);
                block(c, Appearance.mix(Color.WHITE,mint,.33f), 47, 24, 80, 45, 2);
                block(c, dark, 52, 29, 76, 32, 1);
                block(c, dark, 52, 36, 69, 39, 1);
                block(c, dark, 27, 43, 36, 52, 5);
            }
        }
    }

    private File directory() {
        File root = new File(getCacheDir(), "incoming");
        root.mkdirs();
        return root;
    }

    // Copy through the temporary URI grant, since cloud providers can return a non-seekable pipe.
    private void openPdf(Uri uri) {
        if (!"content".equals(uri.getScheme()) || !pdf.isEnabled()) {
            Toast.makeText(this, "Choose a PDF from Files.", Toast.LENGTH_LONG).show();
            return;
        }
        reviewing = true;
        updates.onPause();
        pdf.setEnabled(false);
        pdf.setText("Opening PDF…");
        final int selected = stock;
        new Thread(() -> {
            File copy = null;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException();
                copy = File.createTempFile("shipping-", ".pdf", directory());
                try (FileOutputStream out = new FileOutputStream(copy)) {
                    byte[] bytes = new byte[65536];
                    long total = 0;
                    for (int n; (n = in.read(bytes)) != -1;) {
                        if ((total += n) > 100L * 1024 * 1024 || isFinishing()) throw new IOException();
                        out.write(bytes, 0, n);
                    }
                }
                if (PreviewFiles.count(copy) < 1) throw new IOException();
            } catch (IOException | RuntimeException e) {
                if (copy != null) copy.delete();
                copy = null;
            }
            final File ready = copy;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    if (ready != null) ready.delete();
                    return;
                }
                pdf.setEnabled(true);
                pdf.setText("Open shipping PDF");
                if (ready == null) {
                    resumeChecks();
                    Toast.makeText(this, "Choose a readable, unlocked PDF up to 100 MB.", Toast.LENGTH_LONG).show();
                    return;
                }
                current = ready;
                startActivityForResult(CropActivity.direct(this, current, selected), REVIEW);
            });
        }, "PDF import").start();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        if (current != null) state.putString("current", current.getAbsolutePath());
        super.onSaveInstanceState(state);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_PDF && result == RESULT_OK && data != null && data.getData() != null)
            openPdf(data.getData());
        if (request == REVIEW && current != null) {
            current.delete();
            current = null;
            resumeChecks();
        }
    }

    private void updateQueue() {
        int pending = LabelPrintService.pendingReview().size();
        settings.setText(pending > 0 ? "PB40 print service  ·  Review (" + pending + ")" : "PB40 print service");
    }

    private void resumeChecks() {
        reviewing = false;
        if (resumed && !isFinishing() && !isDestroyed()) updates.onResume();
    }

    @Override protected void onDestroy() {
        updates.close();
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (!reviewing && appearance.matches(this)) updates.onResume();
        LabelPrintService.queueListener = queueChanged;
        updateQueue();
    }

    @Override protected void onPause() {
        resumed = false;
        updates.onPause();
        if (LabelPrintService.queueListener == queueChanged) LabelPrintService.queueListener = null;
        super.onPause();
    }
}
