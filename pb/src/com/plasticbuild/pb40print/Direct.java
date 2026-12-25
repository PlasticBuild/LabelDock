package com.plasticbuild.pb40print;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Foreground Bluetooth jobs. A restored activity never replays a print request. */
@SuppressWarnings("deprecation")
public final class Direct extends Fragment {
    private static final String TAG = "pb40.direct";
    private interface Job { void send(Pb40Bluetooth link) throws Exception; }
    private Job job;
    private String summary;
    private AlertDialog dialog;
    private volatile Pb40Bluetooth active;
    private volatile Thread worker;
    private volatile boolean stopped;
    private int sent;

    public static void printDesign(Activity owner, Bitmap bitmap, int stock, int copies) {
        int[] size = Stock.DOTS[stock];
        if (bitmap == null || bitmap.getWidth() != size[0] || bitmap.getHeight() != size[1]) {
            Toast.makeText(owner, "Check the paper size before printing.", Toast.LENGTH_LONG).show();
            return;
        }
        Direct request = new Direct();
        request.summary = Stock.NAMES[stock] + (copies == 1 ? " · 1 label" : " · " + copies + " copies");
        request.job = link -> {
            Bitmap output = orient(bitmap);
            try {
                for (int i = 0; i < copies; ++i) request.send(link, output, copies);
            } finally {
                output.recycle();
            }
        };
        request.start(owner);
    }

    static Bitmap orient(Bitmap bitmap) {
        // The PB40 starts at the opposite end of the roll.
        Matrix flip = new Matrix();
        flip.setRotate(180);
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), flip, false);
    }

    static Bitmap renderPage(PdfRenderer.Page page, int[] size, int cropMode,
                             RectF bounds, int rotation) {
        if (bounds == null) bounds = LabelRaster.selectCrop(page, cropMode, LabelRaster.full());
        int turns = LabelRaster.resolveRotation(page, rotation, bounds, size);
        return LabelRaster.render(page, bounds, (turns + 2) % 4, size[0], size[1]);
    }

    static void printPdf(Activity owner, File pdf, int stock, int cropMode,
                         Map<Integer, RectF> crops, int rotation) {
        Direct request = new Direct();
        request.summary = Stock.NAMES[stock] + " · All PDF pages";
        request.job = link -> {
            try (PdfRenderer document = LabelRaster.open(pdf)) {
                int count = document.getPageCount();
                if (count < 1) throw new IOException("There are no pages in this PDF.");
                for (int i = 0; i < count; ++i) {
                    if (request.stopped) throw new InterruptedException();
                    try (PdfRenderer.Page page = document.openPage(i)) {
                        Bitmap raster = renderPage(page, Stock.DOTS[stock], cropMode, crops.get(i), rotation);
                        try {
                            request.send(link, raster, count);
                        } finally {
                            raster.recycle();
                        }
                    }
                }
            }
        };
        request.start(owner);
    }

    private void send(Pb40Bluetooth link, Bitmap raster, int count) throws Exception {
        if (stopped) throw new InterruptedException();
        String status = "Sending label " + (sent + 1) + " of " + count + "…";
        Activity owner = getActivity();
        if (owner != null) owner.runOnUiThread(() -> {
            if (isAdded() && dialog != null) dialog.setMessage(status);
        });
        link.print(raster);
        sent++;
    }

    private void start(Activity owner) {
        if (owner.getFragmentManager().findFragmentByTag(TAG) == null) {
            owner.getFragmentManager().beginTransaction().add(this, TAG).commitNow();
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (job == null) {
            remove();
        } else if (Pb40Bluetooth.permitted(getActivity())) {
            choose();
        } else {
            requestPermissions(new String[] {Manifest.permission.BLUETOOTH_CONNECT}, 14);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (!isAdded()) return;
        if (Pb40Bluetooth.permitted(getActivity())) choose();
        else {
            Toast.makeText(getActivity(), "Allow Nearby devices in app settings to print.", Toast.LENGTH_LONG).show();
            remove();
        }
    }

    private void choose() {
        Activity owner = getActivity();
        List<BluetoothDevice> devices;
        String[] names;
        try {
            devices = Pb40Bluetooth.paired(owner);
            names = new String[devices.size()];
            for (int i = 0; i < names.length; ++i) names[i] = devices.get(i).getName();
        } catch (SecurityException e) {
            Toast.makeText(owner, "Allow Nearby devices to use Bluetooth.", Toast.LENGTH_LONG).show();
            remove();
            return;
        }
        AlertDialog.Builder picker = new AlertDialog.Builder(owner)
                .setOnCancelListener(d -> remove()).setNegativeButton("Cancel", (d, i) -> remove());
        if (devices.isEmpty()) {
            picker.setTitle("Pair your PB40")
                    .setMessage("Turn on Bluetooth and pair the PPG_PB40_ printer without the -LE suffix. Then return here and tap Print.")
                    .setPositiveButton("Bluetooth settings", (d, i) -> {
                        remove();
                        owner.startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
                    });
        } else if (devices.size() == 1) {
            picker.setTitle("Print to " + names[0] + "?").setMessage(summary)
                    .setPositiveButton("Print", (d, i) -> transmit(devices.get(0)));
        } else {
            picker.setTitle("Print to PB40 · " + summary)
                    .setItems(names, (d, i) -> transmit(devices.get(i)));
        }
        dialog = picker.show();
    }

    private void transmit(BluetoothDevice device) {
        Activity owner = getActivity();
        dialog = new AlertDialog.Builder(owner).setTitle("PeriPage PB40")
                .setMessage("Connecting…").setCancelable(false)
                .setNegativeButton("Stop", null).show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
            v.setEnabled(false);
            dialog.setMessage("Stopping…");
            stopJob();
        });
        worker = new Thread(() -> {
            String error = null;
            try (Pb40Bluetooth link = new Pb40Bluetooth(device)) {
                active = link;
                if (stopped) throw new InterruptedException();
                link.connect();
                job.send(link);
            } catch (Exception e) {
                error = e instanceof IOException && e.getMessage() != null
                        ? e.getMessage() : "Couldn’t complete the print job.";
            } finally {
                active = null;
                worker = null;
            }
            final String problem = error;
            owner.runOnUiThread(() -> {
                if (!isAdded() || owner.isDestroyed() || owner.isFinishing()) return;
                dialog.dismiss();
                if (stopped || problem != null) {
                    dialog = new AlertDialog.Builder(owner).setTitle(stopped ? "Printing stopped" : "Printing interrupted")
                            .setMessage((stopped ? "" : problem + "\n\n") + "Confirmed labels: " + sent
                                    + ". Check the roll before retrying.")
                            .setOnDismissListener(d -> remove()).setPositiveButton("OK", null).show();
                } else {
                    Toast.makeText(owner, "PB40 confirmed " + sent + (sent == 1 ? " label" : " labels"),
                            Toast.LENGTH_SHORT).show();
                    remove();
                    if (owner instanceof CropActivity) owner.finish();
                }
            });
        }, "PB40 direct print");
        worker.start();
    }

    private void stopJob() {
        stopped = true;
        Thread t = worker;
        if (t != null) t.interrupt();
        Pb40Bluetooth link = active;
        if (link != null) link.closeQuietly();
    }

    private void remove() {
        if (isAdded() && !isRemoving())
            getFragmentManager().beginTransaction().remove(this).commitAllowingStateLoss();
    }

    @Override public void onDestroy() {
        stopJob();
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }
}
