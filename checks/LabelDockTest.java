package dev.plasticbuild.label;

import static org.junit.Assert.*;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.plasticbuild.pb40print.*;
import java.io.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LabelDockTest {
    static View find(View v, String text) {
        if (v instanceof TextView && text.contentEquals(((TextView)v).getText())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)v;
            for (int i=0; i<group.getChildCount(); i++) {
                View hit = find(group.getChildAt(i), text);
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static void snapshot(Activity activity, String name) throws Exception {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400));
        if (System.getProperty("screens") == null) return;
        View root = activity.getWindow().getDecorView();
        Bitmap page = Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(page));
        try (FileOutputStream out = new FileOutputStream(new File(System.getProperty("screens"),name+".png"))) {
            page.compress(Bitmap.CompressFormat.PNG,100,out);
        }
    }

    @Test public void homeRoutes() throws Exception {
        try (org.robolectric.android.controller.ActivityController<Home> ctrl = Robolectric.buildActivity(Home.class)) {
            Home home = ctrl.get();
            home.getSharedPreferences("updates",0).edit().putLong("checked",System.currentTimeMillis()).apply();
            home.setTheme(android.R.style.Theme_Material_Light_NoActionBar);
            ctrl.setup();
            snapshot(home,"home");
            View root = home.getWindow().getDecorView();
            assertTrue(find(root,"Design a D30 label").performClick());
            Intent d30 = Shadows.shadowOf(home).getNextStartedActivity();
            assertEquals(Label.class.getName(),d30.getComponent().getClassName());
            assertEquals(-1,d30.getIntExtra("stock",-2));
            assertTrue(find(root,"Design a PB40 label").performClick());
            Intent pb = Shadows.shadowOf(home).getNextStartedActivity();
            assertEquals(Label.class.getName(),pb.getComponent().getClassName());
            assertEquals(0,pb.getIntExtra("stock",-2));
            assertTrue(find(root,"Open shipping PDF").performClick());
            Intent pick = Shadows.shadowOf(home).getNextStartedActivity();
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,pick.getAction());
            assertEquals("application/pdf",pick.getType());
            assertTrue(find(root,"PB40 print service").performClick());
            assertEquals(SetupActivity.class.getName(),Shadows.shadowOf(home).getNextStartedActivity().getComponent().getClassName());
        }
    }

    @Test public void shippingDesigns() {
        for (int i=0; i<Stock.DOTS.length; i++) {
            for (int mode=0; mode<8; mode++) {
                Design d = new Design();
                d.s[Design.STOCK] = i+1;
                d.s[Design.MODE] = mode;
                d.text = mode==3 ? "1234567890128" : mode==4 ? "BX-42\nPacking list" : mode==7 ? "M3|12" : "BX-42";
                d.photo = Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888);
                d.photo.eraseColor(Color.BLACK);
                Design.Result result = d.render(null);
                assertTrue(i+" / "+mode+" "+result.warning, result.printable);
                assertNull(result.packet);
                assertEquals(Stock.DOTS[i][0],result.bitmap.getWidth());
                assertEquals(Stock.DOTS[i][1],result.bitmap.getHeight());
                result.bitmap.recycle();
            }
        }
    }

    @Test public void editorRoutes() throws Exception {
        for (int selection : new int[]{0,-1}) {
            Intent launch = new Intent(RuntimeEnvironment.getApplication(),Label.class).putExtra("stock",selection);
            try (org.robolectric.android.controller.ActivityController<Label> ctrl = Robolectric.buildActivity(Label.class,launch)) {
                Label label = ctrl.get();
                label.setTheme(android.R.style.Theme_Material_Light_NoActionBar);
                ctrl.setup();
                assertEquals(selection==-1,label.printer!=null);
                label.input.setText(selection<0 ? "M3 × 12 mm\nSocket screws" : "FRAGILE\nHandle with care");
                assertTrue(label.result.printable);
                assertEquals(selection==-1,label.result.packet!=null);
                snapshot(label,selection<0?"d30":"pb40");
                for (int panel=1; panel<=7; panel++) label.panel(panel);
                label.projects.save("example", label.design);
                assertEquals(selection+1,label.projects.load("example").s[Design.STOCK]);
                if (selection>=0) {
                    Shadows.shadowOf(label.getApplication()).grantPermissions(android.Manifest.permission.BLUETOOTH_CONNECT);
                    assertTrue(label.send.performClick());
                    Shadows.shadowOf(Looper.getMainLooper()).idle();
                    AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
                    assertTrue(dialog.isShowing());
                    dialog.cancel();
                    Shadows.shadowOf(Looper.getMainLooper()).idle();
                }
            }
        }
    }
}
